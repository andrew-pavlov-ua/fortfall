package io.github.andrew_pavlov_ua.fortfall.events;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.items.CustomItem;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Starfall: every few hours (with enough players online) a Star crashes at a random wild spot after a warning.
 * Its beacon core is guarded; whoever right-clicks it and survives a channel without taking damage wins Star Shards
 * and money. The main source of Star Shards (Star Shard Spawners find a few more).
 */
public final class Starfall implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final String GUARD_TAG = "fortfall_star_guard";
    private static final EntityType[] GUARDS = {EntityType.WITHER_SKELETON, EntityType.BLAZE, EntityType.VINDICATOR};

    private enum State { IDLE, WARNING, LANDED }

    private final FortfallPlugin plugin;
    private State state = State.IDLE;
    private long nextAt;
    private long impactAt;
    private long fadeAt;
    private long warningMillis;
    private Location target;
    private Block core;
    private final Set<Block> structure = new HashSet<>();
    private final List<Entity> guards = new ArrayList<>();
    private final BossBar countdown = BossBar.bossBar(MM.deserialize(""), 1f, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS);
    private final BossBar channelBar = BossBar.bossBar(MM.deserialize(""), 0f, BossBar.Color.YELLOW, BossBar.Overlay.NOTCHED_10);
    private Player channeler;
    private int channelSeconds;

    public Starfall(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.nextAt = System.currentTimeMillis() + minutes("every-minutes", 120);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    /** Admin trigger. Returns a message for the sender. */
    public String start(int warningSeconds) {
        return start(warningSeconds, null);
    }

    /** near: drop it 25-50 blocks from there instead of 500-3000 from spawn (admin testing). */
    public String start(int warningSeconds, @Nullable Location near) {
        if (state != State.IDLE) {
            return "A Star is already " + (state == State.WARNING ? "falling" : "down") + " at " + coords(target) + ".";
        }
        Location spot = near != null ? pickSpot(near, 25, 50)
                : pickSpot(plugin.getServer().getWorlds().getFirst().getSpawnLocation(),
                plugin.getConfig().getInt("starfall.min-distance", 500), plugin.getConfig().getInt("starfall.max-distance", 3000));
        if (spot == null) {
            return "Could not find a free wild spot for the Star.";
        }
        target = spot;
        warningMillis = warningSeconds * 1000L;
        impactAt = System.currentTimeMillis() + warningMillis;
        state = State.WARNING;
        plugin.getServer().broadcast(MM.deserialize("<light_purple><b>☄ STARFALL</b> <gray>A Star will crash at <white>" + coords(spot)
                + "</white> in " + format(warningMillis) + ". Right-click its core and hold on to win <light_purple>Star Shards</light_purple>!"));
        plugin.getServer().getOnlinePlayers().forEach(p -> {
            p.showTitle(Title.title(MM.deserialize("<light_purple><b>☄ STARFALL"), MM.deserialize("<gray>" + coords(spot) + " in " + format(warningMillis))));
            p.playSound(p, Sound.ENTITY_WITHER_SPAWN, 0.6f, 1.6f);
            p.showBossBar(countdown);
        });
        updateCountdown();
        return "Star falling at " + coords(spot) + ".";
    }

    /** Admin stop / plugin disable: removes everything the Star placed. */
    public void stop() {
        if (state == State.LANDED || state == State.WARNING) {
            cleanup();
        }
    }

    /** One line for /menu. */
    public String status() {
        return switch (state) {
            case WARNING -> "Falling at " + coords(target) + " in " + format(impactAt - System.currentTimeMillis());
            case LANDED -> "Down at " + coords(core.getLocation()) + " — go claim it!";
            case IDLE -> "Next Star in about " + format(Math.max(0, nextAt - System.currentTimeMillis()));
        };
    }

    private void tick() {
        long now = System.currentTimeMillis();
        switch (state) {
            case IDLE -> {
                if (now >= nextAt) {
                    if (plugin.getServer().getOnlinePlayers().size() >= plugin.getConfig().getInt("starfall.min-players", 3)) {
                        start((int) (minutes("warning-minutes", 5) / 1000));
                    } else {
                        nextAt = now + 5 * 60_000L; // not enough players: check again soon
                    }
                }
            }
            case WARNING -> {
                if (now >= impactAt) {
                    impact();
                } else {
                    updateCountdown();
                }
            }
            case LANDED -> {
                if (now >= fadeAt) {
                    plugin.getServer().broadcast(MM.deserialize("<light_purple>☄ <gray>Nobody claimed the Star at " + coords(core.getLocation()) + ". It faded away."));
                    cleanup();
                } else {
                    channelTick();
                }
            }
        }
    }

    private void updateCountdown() {
        long left = Math.max(0, impactAt - System.currentTimeMillis());
        countdown.name(MM.deserialize("<light_purple>☄ Star falls at <white>" + coords(target) + "</white> in <white>" + format(left)));
        countdown.progress(warningMillis == 0 ? 0f : Math.clamp((float) left / warningMillis, 0f, 1f));
    }

    private void impact() {
        World world = target.getWorld();
        int x = target.getBlockX();
        int z = target.getBlockZ();
        Location blast = world.getHighestBlockAt(x, z).getLocation().add(0.5, 1, 0.5);
        world.createExplosion(blast, 5f, false, true);
        world.spawnParticle(Particle.EXPLOSION_EMITTER, blast, 3);
        world.playSound(blast, Sound.ENTITY_GENERIC_EXPLODE, 6f, 0.5f);
        // Beacon on an iron base: its beam marks the Star from far away. Stained glass tints it purple.
        Block ground = world.getHighestBlockAt(x, z);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                place(ground.getRelative(dx, 0, dz), Material.IRON_BLOCK);
            }
        }
        core = ground.getRelative(0, 1, 0);
        keepLoaded(true); // guards aren't saved with the chunk, so an unloaded Star would lose them all
        place(core, Material.BEACON);
        place(core.getRelative(0, 1, 0), Material.PURPLE_STAINED_GLASS);
        int count = plugin.getConfig().getInt("starfall.guards", 6);
        for (int i = 0; i < count; i++) {
            spawnGuard(world, i, 6);
        }
        state = State.LANDED;
        fadeAt = System.currentTimeMillis() + minutes("despawn-minutes", 20);
        plugin.getServer().getOnlinePlayers().forEach(p -> p.hideBossBar(countdown));
        plugin.getServer().broadcast(MM.deserialize("<light_purple><b>☄ The Star has landed</b> <gray>at <white>" + coords(core.getLocation())
                + "</white>. Defeat its Star Guardians, then right-click the beacon and survive " + channelLength() + "s to win it!"));
    }

    /** The 5x5 chunks around the Star, which covers where guards spawn and roam. */
    private void keepLoaded(boolean keep) {
        World world = core.getWorld();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int cx = (core.getX() >> 4) + dx, cz = (core.getZ() >> 4) + dz;
                if (keep) {
                    world.addPluginChunkTicket(cx, cz, plugin);
                } else {
                    world.removePluginChunkTicket(cx, cz, plugin);
                }
            }
        }
    }

    /** An armored Star Guardian somewhere within {@code radius} of the core. */
    private void spawnGuard(World world, int i, int radius) {
        Location at = core.getLocation().add(ThreadLocalRandom.current().nextInt(-radius, radius + 1), 0, ThreadLocalRandom.current().nextInt(-radius, radius + 1));
        at = world.getHighestBlockAt(at).getLocation().add(0.5, 1, 0.5);
        double healthTimes = plugin.getConfig().getDouble("starfall.guard-health", 3);
        guards.add(world.spawnEntity(at, GUARDS[i % GUARDS.length], org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CUSTOM, entity -> {
            entity.addScoreboardTag(GUARD_TAG);
            entity.customName(MM.deserialize("<light_purple>Star Guardian"));
            entity.setPersistent(false);
            if (entity instanceof LivingEntity living) {
                living.setRemoveWhenFarAway(false);
                scale(living, Attribute.MAX_HEALTH, healthTimes);
                living.setHealth(living.getAttribute(Attribute.MAX_HEALTH).getValue());
                scale(living, Attribute.ATTACK_DAMAGE, 1.5);
                scale(living, Attribute.MOVEMENT_SPEED, 1.15);
                org.bukkit.inventory.EntityEquipment gear = living.getEquipment();
                if (gear != null) { // diamond armor that never drops, so guards can't be farmed for it
                    gear.setHelmet(new org.bukkit.inventory.ItemStack(Material.DIAMOND_HELMET), true);
                    gear.setChestplate(new org.bukkit.inventory.ItemStack(Material.DIAMOND_CHESTPLATE), true);
                    gear.setLeggings(new org.bukkit.inventory.ItemStack(Material.DIAMOND_LEGGINGS), true);
                    gear.setBoots(new org.bukkit.inventory.ItemStack(Material.DIAMOND_BOOTS), true);
                    for (org.bukkit.inventory.EquipmentSlot slot : org.bukkit.inventory.EquipmentSlot.values()) {
                        gear.setDropChance(slot, 0f);
                    }
                }
            }
        }));
    }

    private static void scale(LivingEntity living, Attribute attribute, double times) {
        AttributeInstance value = living.getAttribute(attribute);
        if (value != null) {
            value.setBaseValue(value.getBaseValue() * times);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (state != State.LANDED || event.getAction() != Action.RIGHT_CLICK_BLOCK || !core.equals(event.getClickedBlock())) {
            return;
        }
        event.setCancelled(true); // no beacon menu
        Player player = event.getPlayer();
        if (channeler != null && channeler != player) {
            player.sendMessage(MM.deserialize("<red>" + channeler.getName() + " is claiming the Star. Stop them!"));
            return;
        }
        guards.removeIf(guard -> !guard.isValid());
        if (channeler == null && !guards.isEmpty()) {
            player.sendMessage(MM.deserialize("<red>The Star is still guarded: " + guards.size() + " Star Guardian" + (guards.size() == 1 ? "" : "s") + " left."));
            return;
        }
        if (channeler == null) {
            channeler = player;
            channelSeconds = 0;
            player.sendMessage(MM.deserialize("<yellow>Claiming the Star. Stay close and don't get hit for " + channelLength() + "s!"));
            updateChannelBar();
        }
    }

    private void channelTick() {
        if (channeler == null) {
            return;
        }
        if (!channeler.isOnline() || channeler.isDead() || channeler.getWorld() != core.getWorld()
                || channeler.getLocation().distanceSquared(core.getLocation().add(0.5, 0.5, 0.5)) > 36) {
            interrupt("left the Star");
            return;
        }
        channelSeconds++;
        int every = plugin.getConfig().getInt("starfall.reinforce-seconds", 15);
        if (every > 0 && channelSeconds % every == 0) { // the Star calls for help while it's being claimed
            for (int i = 0; i < 2; i++) {
                spawnGuard(core.getWorld(), i, 8);
            }
            core.getWorld().playSound(core.getLocation(), Sound.ENTITY_EVOKER_PREPARE_SUMMON, 2f, 0.8f);
        }
        core.getWorld().spawnParticle(Particle.END_ROD, core.getLocation().add(0.5, 1.5, 0.5), 10, 0.4, 0.6, 0.4, 0.02);
        if (channelSeconds >= channelLength()) {
            win(channeler);
        } else {
            updateChannelBar();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        // Only real hits from mobs or players (projectiles too); not falls, fire, or a hit blocked by a shield.
        if (channeler != null && event.getEntity() == channeler && !event.isCancelled()
                && event instanceof org.bukkit.event.entity.EntityDamageByEntityEvent && event.getFinalDamage() > 0) {
            interrupt("were hit");
        }
    }

    private void interrupt(String why) {
        Player stopped = channeler;
        channeler = null;
        channelSeconds = 0;
        hideChannelBar();
        if (stopped != null) {
            stopped.sendMessage(MM.deserialize("<red>Star claim interrupted: you " + why + "."));
        }
    }

    private void updateChannelBar() {
        channelBar.name(MM.deserialize("<yellow>" + channeler.getName() + " is claiming the Star <white>" + channelSeconds + "/" + channelLength() + "s"));
        channelBar.progress(Math.clamp((float) channelSeconds / channelLength(), 0f, 1f));
        for (Player p : core.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(core.getLocation()) < 64 * 64) {
                p.showBossBar(channelBar);
            } else {
                p.hideBossBar(channelBar);
            }
        }
    }

    private void hideChannelBar() {
        plugin.getServer().getOnlinePlayers().forEach(p -> p.hideBossBar(channelBar));
    }

    private void win(Player player) {
        FileConfiguration config = plugin.getConfig();
        int shards = ThreadLocalRandom.current().nextInt(config.getInt("starfall.shards-min", 3), config.getInt("starfall.shards-max", 6) + 1);
        double money = ThreadLocalRandom.current().nextDouble(config.getDouble("starfall.money-min", 5000), config.getDouble("starfall.money-max", 15000));
        player.getInventory().addItem(plugin.items().create(CustomItem.STAR_SHARD, shards))
                .values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        String paid = "";
        if (plugin.economy() != null) {
            plugin.economy().depositPlayer(player, Math.round(money));
            paid = " and " + plugin.economy().format(Math.round(money));
        }
        player.playSound(player, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        plugin.titles().count(player.getUniqueId(), "stars", io.github.andrew_pavlov_ua.fortfall.titles.Titles.Kind.STARGAZER, 1, io.github.andrew_pavlov_ua.fortfall.titles.Titles.Kind.STAR_HOARDER, 5);
        plugin.cases().give(player, io.github.andrew_pavlov_ua.fortfall.cases.Cases.Type.TREASURE, 1);
        plugin.getServer().broadcast(MM.deserialize("<light_purple><b>☄ " + player.getName() + " claimed the Star!</b> <gray>("
                + shards + " Star Shards" + paid + " and a Treasure Key)"));
        cleanup();
    }

    private void cleanup() {
        structure.forEach(block -> block.setType(Material.AIR));
        structure.clear();
        guards.forEach(Entity::remove);
        guards.clear();
        if (core != null) {
            keepLoaded(false);
        }
        channeler = null;
        hideChannelBar();
        plugin.getServer().getOnlinePlayers().forEach(p -> p.hideBossBar(countdown));
        state = State.IDLE;
        core = null;
        nextAt = System.currentTimeMillis() + minutes("every-minutes", 120);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (state == State.WARNING) {
            event.getPlayer().showBossBar(countdown);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (structure.contains(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(structure::contains);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(structure::contains);
    }

    private void place(Block block, Material material) {
        block.setType(material);
        structure.add(block);
    }

    /** A random wild spot min-max blocks from center: inside the border, on land, away from claims. */
    private @Nullable Location pickSpot(Location center, int min, int max) {
        World world = center.getWorld();
        for (int attempt = 0; attempt < 25; attempt++) {
            double angle = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
            double distance = ThreadLocalRandom.current().nextDouble(min, max);
            int x = center.getBlockX() + (int) (Math.cos(angle) * distance);
            int z = center.getBlockZ() + (int) (Math.sin(angle) * distance);
            Block top = world.getHighestBlockAt(x, z);
            if (!world.getWorldBorder().isInside(top.getLocation()) || top.isLiquid() || top.getType() == Material.ICE || nearClaim(top.getLocation())) {
                continue;
            }
            return top.getLocation();
        }
        return null;
    }

    private static boolean nearClaim(Location at) {
        for (int dx = -24; dx <= 24; dx += 12) {
            for (int dz = -24; dz <= 24; dz += 12) {
                if (GriefPrevention.instance.dataStore.getClaimAt(at.clone().add(dx, 0, dz), true, null) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    private int channelLength() {
        return plugin.getConfig().getInt("starfall.channel-seconds", 30);
    }

    private long minutes(String key, int fallback) {
        return plugin.getConfig().getLong("starfall." + key, fallback) * 60_000L;
    }

    private static String coords(Location at) {
        return at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ();
    }

    static String format(long millis) {
        long seconds = Math.max(0, millis / 1000);
        return seconds >= 60 ? (seconds / 60) + "m " + (seconds % 60) + "s" : seconds + "s";
    }
}
