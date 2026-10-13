package io.github.andrew_pavlov_ua.fortfall.raid;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.items.CustomItem;
import io.github.andrew_pavlov_ua.fortfall.items.Items;
import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.ClaimPermission;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Raid rules on top of GriefPrevention (configured with BlockClaimExplosions=false):
 * admin claims are immune to all explosions, player claims only to non-TNT explosions.
 * TNT placed where the claim forbids building is primed instead of placed, so raiders can push inward.
 */
public final class RaidListener implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final String REINFORCED = CustomItem.REINFORCED_OBSIDIAN.id();
    private static final String ALARM = CustomItem.CLAIM_ALARM.id();

    private final FortfallPlugin plugin;
    private final Items items;
    private final BlockStore store;
    private final NamespacedKey breachKey;
    private final NamespacedKey hitsKey;
    private final Map<Block, Long> alarmCooldowns = new HashMap<>();

    public RaidListener(FortfallPlugin plugin, Items items) {
        this.plugin = plugin;
        this.items = items;
        this.store = new BlockStore(plugin);
        this.breachKey = new NamespacedKey(plugin, "breach");
        this.hitsKey = new NamespacedKey(plugin, "breach_hits");
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlockPlaced();
        CustomItem type = items.of(event.getItemInHand());

        if (type == CustomItem.REINFORCED_OBSIDIAN || type == CustomItem.CLAIM_ALARM) {
            if (!event.isCancelled()) {
                String value = type == CustomItem.CLAIM_ALARM
                        ? player.getUniqueId().toString()
                        : new Reinforced(player.getUniqueId(), plugin.getConfig().getInt("reinforced-obsidian.hits", 3)).encode();
                store.set(type.id(), block, value);
            }
            return;
        }

        boolean breach = type == CustomItem.BREACH_CHARGE || type == CustomItem.STAR_CHARGE;
        if (!breach && (type != null || event.getItemInHand().getType() != Material.TNT)) {
            return;
        }
        Claim claim = claimAt(block.getLocation());
        if (claim != null && claim.isAdminClaim()) {
            if (breach) {
                event.setCancelled(true); // would otherwise be placed as plain TNT
            }
            return; // spawn: normal claim rules, no raiding
        }
        boolean claimDenied = claim != null && claim.checkPermission(player, ClaimPermission.Build, event) != null;
        if (event.isCancelled() && !claimDenied) {
            return; // blocked by something other than the claim
        }
        if (!plugin.isAuthenticated(player) || (!breach && !claimDenied)) {
            return; // plain TNT on your own/unclaimed land is placed normally
        }

        event.setCancelled(true);
        if (player.getGameMode() != GameMode.CREATIVE) {
            PlayerInventory inventory = player.getInventory();
            ItemStack held = inventory.getItem(event.getHand());
            held.subtract();
            inventory.setItem(event.getHand(), held);
        }
        String section = breach ? "breach-charge" : "tnt";
        block.getWorld().spawn(block.getLocation().add(0.5, 0, 0.5), TNTPrimed.class, tnt -> {
            tnt.setFuseTicks(plugin.getConfig().getInt(section + ".fuse-ticks", 80));
            tnt.setSource(player);
            if (breach) {
                tnt.getPersistentDataContainer().set(breachKey, PersistentDataType.BOOLEAN, true);
                tnt.getPersistentDataContainer().set(hitsKey, PersistentDataType.INTEGER, type == CustomItem.STAR_CHARGE ? 2 : 1);
            }
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void onPrime(ExplosionPrimeEvent event) {
        if (event.getEntity() instanceof TNTPrimed tnt) {
            event.setRadius((float) plugin.getConfig().getDouble(isBreach(tnt) ? "breach-charge.power" : "tnt.power", 4.0));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        boolean raid = event.getEntity() instanceof TNTPrimed;
        protect(event.blockList(), raid);
        if (raid) {
            if (event.getEntity() instanceof TNTPrimed tnt && isBreach(tnt)) {
                breach(event.getLocation(), tnt.getPersistentDataContainer().getOrDefault(hitsKey, PersistentDataType.INTEGER, 1),
                        tnt.getSource() instanceof Player bomber ? bomber : null);
            }
            ringAlarms(event.getLocation());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        protect(event.blockList(), false);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        Player player = event.getPlayer();
        String reinforced = store.get(REINFORCED, block);
        if (reinforced != null) {
            if (!Reinforced.parse(reinforced).owner().equals(player.getUniqueId()) && !player.hasPermission("fortfall.admin")) {
                event.setCancelled(true);
                player.sendActionBar(MM.deserialize("<red>Reinforced. Only a Breach Charge can break this."));
                return;
            }
            dropAs(event, CustomItem.REINFORCED_OBSIDIAN);
        } else if (store.get(ALARM, block) != null) {
            dropAs(event, CustomItem.CLAIM_ALARM);
        }
    }

    private void dropAs(BlockBreakEvent event, CustomItem type) {
        store.remove(type.id(), event.getBlock());
        event.setDropItems(false);
        event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), items.create(type, 1));
    }

    /** Admin claims lose nothing; player claims only lose blocks to raid explosions; alarms are blast-proof. */
    private void protect(List<Block> blocks, boolean raid) {
        Claim cached = null;
        java.util.Set<java.util.UUID> hitOwners = new java.util.HashSet<>();
        for (Iterator<Block> it = blocks.iterator(); it.hasNext(); ) {
            Block block = it.next();
            Claim claim = GriefPrevention.instance.dataStore.getClaimAt(block.getLocation(), true, cached);
            if (claim != null) {
                cached = claim;
            }
            if ((claim != null && (claim.isAdminClaim() || !raid)) || store.get(ALARM, block) != null) {
                it.remove();
            } else if (claim != null && claim.getOwnerID() != null) {
                hitOwners.add(claim.getOwnerID());
            }
        }
        hitOwners.forEach(plugin.raidReport()::blast); // offline owners hear about it when they log in
    }

    /** hits: Reinforced Obsidian hits per charge (Breach Charge 1, Star Charge 2). */
    private void breach(Location center, int hits, Player bomber) {
        FileConfiguration config = plugin.getConfig();
        int radius = config.getInt("breach-charge.radius", 3);
        List<String> breakable = config.getStringList("breach-charge.breakable");
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + y * y + z * z > radius * radius) {
                        continue;
                    }
                    Block block = center.clone().add(x, y, z).getBlock();
                    if (!breakable.contains(block.getType().name())) {
                        continue;
                    }
                    Claim claim = claimAt(block.getLocation());
                    if (claim != null && claim.isAdminClaim()) {
                        continue;
                    }
                    String raw = store.get(REINFORCED, block);
                    if (raw == null) {
                        block.breakNaturally();
                        continue;
                    }
                    Reinforced next = Reinforced.parse(raw);
                    for (int i = 0; i < hits; i++) {
                        next = next.hit();
                    }
                    if (next.destroyed()) {
                        store.remove(REINFORCED, block);
                        if (bomber != null) {
                            plugin.titles().award(bomber.getUniqueId(), io.github.andrew_pavlov_ua.fortfall.titles.Titles.Kind.DEMOLITIONIST);
                        }
                        block.setType(Material.AIR);
                    } else {
                        store.set(REINFORCED, block, next.encode());
                        block.getWorld().spawnParticle(Particle.BLOCK_CRUMBLE, block.getLocation().add(0.5, 0.5, 0.5), 20, block.getBlockData());
                    }
                }
            }
        }
    }

    private void ringAlarms(Location at) {
        long now = System.currentTimeMillis();
        long cooldown = plugin.getConfig().getLong("claim-alarm.cooldown-seconds", 30) * 1000;
        store.near(ALARM, at, plugin.getConfig().getInt("claim-alarm.radius", 24)).forEach((block, owner) -> {
            if (block.getType() != Material.BELL) {
                store.remove(ALARM, block); // moved or replaced by other means
                return;
            }
            if (alarmCooldowns.getOrDefault(block, 0L) > now) {
                return;
            }
            alarmCooldowns.put(block, now + cooldown);
            block.getWorld().playSound(block.getLocation(), Sound.BLOCK_BELL_USE, 3f, 1f);
            Player player = Bukkit.getPlayer(UUID.fromString(owner));
            if (player != null) {
                player.showTitle(Title.title(MM.deserialize("<red><b>RAID!"), MM.deserialize("<gray>Explosion near your alarm")));
                player.sendMessage(MM.deserialize("<red><b>⚠ RAID</b> <gray>Explosion near your Claim Alarm at <white>"
                        + block.getX() + " " + block.getY() + " " + block.getZ()));
                player.playSound(player, Sound.BLOCK_BELL_USE, 1f, 0.6f);
            }
        });
    }

    private boolean isBreach(TNTPrimed tnt) {
        return tnt.getPersistentDataContainer().has(breachKey);
    }

    private static Claim claimAt(Location location) {
        return GriefPrevention.instance.dataStore.getClaimAt(location, true, null);
    }
}
