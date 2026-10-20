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
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Raid rules on top of GriefPrevention (configured with BlockClaimExplosions=false):
 * admin claims are immune to all explosions, player claims only to non-TNT explosions.
 * TNT placed where the claim forbids building is primed instead of placed, so raiders can push inward.
 * Reinforced Obsidian has tiers I-V, but a tier only counts up to the level of the Heart guarding the claim.
 * Charges are the only way through someone's walls; the Mason's Pickaxe is a building tool.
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
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> plugin.getServer().getWorlds()
                .forEach(world -> java.util.Arrays.stream(world.getLoadedChunks()).forEach(this::upkeep)), 1200L, 72_000L);
    }

    /** Chunks that were unloaded catch up on upkeep as soon as someone comes near. */
    @EventHandler
    public void onChunkLoad(org.bukkit.event.world.ChunkLoadEvent event) {
        upkeep(event.getChunk());
    }

    private void upkeep(org.bukkit.Chunk chunk) {
        if (plugin.hearts() == null) {
            return; // a chunk loaded while the plugin is still starting
        }
        long now = System.currentTimeMillis();
        long every = plugin.hearts().upkeepHours() * 3_600_000L;
        store.in(REINFORCED, chunk).forEach((block, raw) -> {
            Reinforced state = Reinforced.parse(raw);
            Reinforced kept = state.upkeep(guardLevel(block, state) > 0, now, every);
            if (!kept.equals(state)) {
                store.set(REINFORCED, block, kept.encode());
            }
        });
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
                        : new Reinforced(player.getUniqueId(), items.tier(event.getItemInHand()), 0).encode();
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
            Reinforced state = Reinforced.parse(reinforced);
            if (!state.owner().equals(player.getUniqueId()) && !player.hasPermission("fortfall.admin")) {
                event.setCancelled(true);
                player.sendActionBar(MM.deserialize("<red>Reinforced. Only Breach Charges can break this."));
                return;
            }
            long lock = plugin.getConfig().getLong("reinforced-obsidian.repair-lock-minutes", 10) * 60_000L;
            if (state.repairLocked(System.currentTimeMillis(), lock)) {
                event.setCancelled(true);
                long minutes = (lock - (System.currentTimeMillis() - state.hitAt())) / 60_000 + 1;
                player.sendActionBar(MM.deserialize("<red>Hit by a charge recently: you can pick it up in " + minutes + " min."));
                return;
            }
            dropAs(event, CustomItem.REINFORCED_OBSIDIAN, state.tier());
        } else if (store.get(ALARM, block) != null) {
            dropAs(event, CustomItem.CLAIM_ALARM, 1);
        }
    }

    /** Mason's Pickaxe digs obsidian faster: Haste that grows with its tier, refreshed each time a block is started. */
    @EventHandler(ignoreCancelled = true)
    public void onDig(BlockDamageEvent event) {
        ItemStack tool = event.getItemInHand();
        if (items.of(tool) == CustomItem.SIEGE_PICKAXE && breakable().contains(event.getBlock().getType().name())) {
            event.getPlayer().addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 200, items.tier(tool) * 2 - 1, true, false, false));
        }
    }

    private void dropAs(BlockBreakEvent event, CustomItem type, int tier) {
        store.remove(type.id(), event.getBlock());
        event.setDropItems(false);
        event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), items.create(type, 1, tier));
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
        List<String> breakable = breakable();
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
                    hit(block, Reinforced.parse(raw).hit(hits, System.currentTimeMillis()), bomber);
                }
            }
        }
    }

    private void hit(Block block, Reinforced next, @org.jetbrains.annotations.Nullable Player raider) {
        List<Integer> tierHits = plugin.getConfig().getIntegerList("reinforced-obsidian.tier-hits");
        int level = guardLevel(block, next);
        if (next.destroyed(tierHits, level)) {
            store.remove(REINFORCED, block);
            if (raider != null) {
                plugin.titles().award(raider.getUniqueId(), io.github.andrew_pavlov_ua.fortfall.titles.Titles.Kind.DEMOLITIONIST);
            }
            block.setType(Material.AIR);
            return;
        }
        store.set(REINFORCED, block, next.encode());
        block.getWorld().spawnParticle(Particle.BLOCK_CRUMBLE, block.getLocation().add(0.5, 0.5, 0.5), 20, block.getBlockData());
        if (raider != null) {
            raider.sendActionBar(MM.deserialize("<gray>Reinforced Obsidian " + roman(Reinforced.effectiveTier(next.tier(), level))
                    + ": <white>" + next.hitsLeft(tierHits, level) + "</white> hits left"));
        }
    }

    /** Level of the Heart guarding the block: the claim owner's, or the block owner's outside claims. 0 = no Heart. */
    private int guardLevel(Block block, Reinforced state) {
        Claim claim = claimAt(block.getLocation());
        var heart = claim != null ? plugin.hearts().heartIn(claim) : plugin.hearts().store().of(state.owner());
        return heart == null ? 0 : heart.level;
    }

    private List<String> breakable() {
        return plugin.getConfig().getStringList("breach-charge.breakable");
    }

    private static String roman(int level) {
        return io.github.andrew_pavlov_ua.fortfall.heart.FortressHearts.roman(level);
    }

    private void ringAlarms(Location at) {
        long now = System.currentTimeMillis();
        long cooldown = plugin.getConfig().getLong("claim-alarm.cooldown-seconds", 30) * 1000;
        int radius = plugin.getConfig().getInt("claim-alarm.radius", 24);
        int perLevel = plugin.getConfig().getInt("claim-alarm.radius-per-heart-level", 8);
        store.near(ALARM, at, radius + perLevel * plugin.hearts().rules().maxLevel()).forEach((block, owner) -> {
            if (block.getType() != Material.BELL) {
                store.remove(ALARM, block); // moved or replaced by other means
                return;
            }
            var claimHeart = plugin.hearts().heartAt(block.getLocation());
            var heart = claimHeart != null ? claimHeart : plugin.hearts().store().of(UUID.fromString(owner)); // the Heart of the bell's claim
            int reach = radius + perLevel * (heart == null ? 0 : heart.level); // a bigger Heart hears further
            if (block.getLocation().distanceSquared(at) > (double) reach * reach) {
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
