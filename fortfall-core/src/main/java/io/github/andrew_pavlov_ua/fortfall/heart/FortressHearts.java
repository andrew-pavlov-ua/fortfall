package io.github.andrew_pavlov_ua.fortfall.heart;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.heart.HeartStore.Heart;
import io.github.andrew_pavlov_ua.fortfall.items.CustomItem;
import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.ClaimPermission;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import me.ryanhamshire.GriefPrevention.PlayerData;
import net.ess3.api.events.UserBalanceUpdateEvent;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Fortress Hearts: one per claim (a player can have one in each of their claims). Holds a Treasury (10% of earnings flow in), gives
 * level-based bonuses boosted by friends' Hearts nearby, and can be cracked by raiders (60s+ channel) to steal part
 * of the Treasury.
 */
public final class FortressHearts implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    /** A crack in progress. */
    private static final class Crack {
        final Player raider;
        int seconds;
        final BossBar bar = BossBar.bossBar(MM.deserialize(""), 0f, BossBar.Color.RED, BossBar.Overlay.NOTCHED_10);

        Crack(Player raider) {
            this.raider = raider;
        }
    }

    private final FortfallPlugin plugin;
    private final HeartStore store;
    private final NamespacedKey levelKey;
    private final Map<Heart, Crack> cracks = new HashMap<>();
    private final Map<String, Long> intruderAlerts = new HashMap<>();
    private boolean payingOut; // our own deposits to players must not be taxed into the Treasury again
    private boolean dirty;

    public FortressHearts(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.store = new HeartStore(plugin);
        this.levelKey = new NamespacedKey(plugin, "heart_level");
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::crackTick, 20L, 20L);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::auraTick, 40L, 40L);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::minuteTick, 100L, 1200L);
    }

    public HeartStore store() {
        return store;
    }

    public long upkeepHours() {
        return plugin.getConfig().getLong("reinforced-obsidian.upkeep-hours", 24);
    }

    public HeartRules rules() {
        return HeartRules.from(plugin.getConfig().getConfigurationSection("heart"));
    }

    // ---------------------------------------------------------------- placing and protecting

    public ItemStack heartItem(int level) {
        ItemStack stack = plugin.items().create(CustomItem.FORTRESS_HEART, 1);
        stack.editMeta(meta -> {
            meta.getPersistentDataContainer().set(levelKey, PersistentDataType.INTEGER, level);
            meta.displayName(MM.deserialize("<!i>" + CustomItem.FORTRESS_HEART.displayName() + " " + roman(level))); // level shows in /ah listings
            var lore = new java.util.ArrayList<>(java.util.Objects.requireNonNullElse(meta.lore(), java.util.List.of()));
            lore.addFirst(MM.deserialize("<!i><gold>Level " + roman(level)));
            meta.lore(lore);
        });
        return stack;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (plugin.items().of(event.getItemInHand()) != CustomItem.FORTRESS_HEART) {
            return;
        }
        Player player = event.getPlayer();
        Claim claim = GriefPrevention.instance.dataStore.getClaimAt(event.getBlock().getLocation(), false, null);
        Heart existing = claim == null ? null : heartIn(claim);
        if (existing != null) {
            event.setCancelled(true);
            player.sendMessage(MM.deserialize("<red>This claim already has a Fortress Heart at " + coords(existing.location) + ". One per claim."));
            return;
        }
        if (claim == null || claim.isAdminClaim() || !player.getUniqueId().equals(claim.getOwnerID())) {
            event.setCancelled(true);
            player.sendMessage(MM.deserialize("<red>Place your Fortress Heart inside your own claim. <gray>(/claim help)"));
            return;
        }
        int level = event.getItemInHand().getPersistentDataContainer().getOrDefault(levelKey, PersistentDataType.INTEGER, 1);
        Heart heart = store.create(player.getUniqueId(), event.getBlock().getLocation(), level);
        plugin.titles().award(player.getUniqueId(), io.github.andrew_pavlov_ua.fortfall.titles.Titles.Kind.LANDLORD);
        syncClaimBonus(heart.owner);
        player.showTitle(Title.title(MM.deserialize("<gold><b>Fortress Heart"), MM.deserialize("<gray>Your base has a soul. Right-click it.")));
        player.playSound(player, Sound.BLOCK_BEACON_ACTIVATE, 1f, 0.8f);
        player.sendMessage(MM.deserialize("<gold>Fortress Heart placed (level " + roman(level) + ").</gold> <gray>10% of what you earn now goes into its "
                + "Treasury. Raiders who crack it steal part of it. Right-click it to upgrade, deposit or withdraw."));
    }

    /** Places a Heart without an item (the admin showcase base); the caller has set the block. */
    public Heart place(UUID owner, Location at, int level) {
        Heart heart = store.create(owner, at, level);
        syncClaimBonus(owner);
        return heart;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBreak(BlockBreakEvent event) {
        Heart heart = store.at(event.getBlock());
        if (heart != null) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(MM.deserialize(heart.owner.equals(event.getPlayer().getUniqueId())
                    ? "<gray>Pick your Heart up from its menu (right-click)." : "<red>A Fortress Heart can't be broken. Right-click it to crack it."));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(block -> store.at(block) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(block -> store.at(block) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(block -> store.at(block) != null)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(block -> store.at(block) != null)) {
            event.setCancelled(true);
        }
    }

    /** Owner, friends, trusted players and spectators open its menu; anyone else starts cracking it. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        Heart heart = store.at(event.getClickedBlock());
        if (heart == null) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (isAlly(player, heart) || player.getGameMode() == org.bukkit.GameMode.SPECTATOR) { // spectators look, never crack: the menu is view-only unless you own it
            HeartMenu.open(plugin, this, player, heart);
        } else {
            startCrack(player, heart);
        }
    }

    // ---------------------------------------------------------------- cracking

    private void startCrack(Player raider, Heart heart) {
        long now = System.currentTimeMillis();
        if (!plugin.isAuthenticated(raider)) {
            return;
        }
        if (heart.shieldUntil > now) {
            raider.sendMessage(MM.deserialize("<gray>This Heart was cracked recently. Shielded for another "
                    + duration(heart.shieldUntil - now) + "."));
            return;
        }
        Crack crack = cracks.get(heart);
        if (crack != null) {
            if (crack.raider != raider) {
                raider.sendMessage(MM.deserialize("<red>" + crack.raider.getName() + " is already cracking this Heart."));
            }
            return;
        }
        cracks.put(heart, new Crack(raider));
        int needed = needed(heart);
        raider.sendMessage(MM.deserialize("<yellow>Cracking the Fortress Heart: stay within 5 blocks and don't get hit for " + needed + "s."));
        alertAllies(heart, "<red><b>⚠ HEART UNDER ATTACK</b> <gray>" + raider.getName() + " is cracking " + ownerName(heart)
                + "'s Fortress Heart at <white>" + coords(heart.location) + "</white> (" + needed + "s)");
    }

    private void crackTick() {
        for (var it = cracks.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            Heart heart = entry.getKey();
            Crack crack = entry.getValue();
            Player raider = crack.raider;
            if (!raider.isOnline() || raider.isDead() || raider.getWorld() != heart.location.getWorld()
                    || raider.getLocation().distanceSquared(heart.location.clone().add(0.5, 0.5, 0.5)) > 25 || store.at(heart.block()) != heart) {
                it.remove();
                hide(crack);
                raider.sendMessage(MM.deserialize("<red>Crack interrupted: you left the Heart."));
                plugin.titles().award(heart.owner, io.github.andrew_pavlov_ua.fortfall.titles.Titles.Kind.UNBREAKABLE);
                continue;
            }
            crack.seconds++;
            int needed = needed(heart);
            heart.location.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, heart.location.clone().add(0.5, 1.2, 0.5), 4, 0.3, 0.3, 0.3);
            if (crack.seconds >= needed) {
                it.remove();
                hide(crack);
                cracked(heart, raider);
                continue;
            }
            crack.bar.name(MM.deserialize("<red>" + raider.getName() + " is cracking " + ownerName(heart) + "'s Heart <white>" + crack.seconds + "/" + needed + "s"));
            crack.bar.progress(Math.clamp((float) crack.seconds / needed, 0f, 1f));
            for (Player p : heart.location.getWorld().getPlayers()) {
                if (p.getLocation().distanceSquared(heart.location) < 48 * 48) {
                    p.showBossBar(crack.bar);
                } else {
                    p.hideBossBar(crack.bar);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        for (var it = cracks.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            Crack crack = entry.getValue();
            if (crack.raider == event.getEntity()) {
                it.remove();
                plugin.titles().award(entry.getKey().owner, io.github.andrew_pavlov_ua.fortfall.titles.Titles.Kind.UNBREAKABLE);
                hide(crack);
                crack.raider.sendMessage(MM.deserialize("<red>Crack interrupted: you were hit."));
            }
        }
    }

    private void cracked(Heart heart, Player raider) {
        HeartRules rules = rules();
        double stolen = Math.floor(heart.treasury * rules.stealFraction(heart.level));
        heart.treasury -= stolen;
        heart.level = Math.max(1, heart.level - 1);
        heart.shieldUntil = System.currentTimeMillis() + rules.shieldHours() * 3_600_000L;
        store.save();
        syncClaimBonus(heart.owner);
        if (stolen > 0 && plugin.economy() != null) {
            plugin.economy().depositPlayer(raider, stolen);
        }
        String money = plugin.economy() == null ? String.valueOf(stolen) : plugin.economy().format(stolen);
        plugin.titles().count(raider.getUniqueId(), "hearts", io.github.andrew_pavlov_ua.fortfall.titles.Titles.Kind.HEARTBREAKER, 1, io.github.andrew_pavlov_ua.fortfall.titles.Titles.Kind.SERIAL_HEARTBREAKER, 5);
        heart.location.getWorld().playSound(heart.location, Sound.ENTITY_WITHER_BREAK_BLOCK, 2f, 0.7f);
        heart.location.getWorld().spawnParticle(Particle.EXPLOSION, heart.location.clone().add(0.5, 1, 0.5), 3);
        plugin.raidReport().note(heart.owner, "<dark_red>☠</dark_red> <yellow>" + raider.getName() + "</yellow> <gray>cracked your Fortress Heart and stole</gray> <green>"
                + money + "</green> <gray>(it is now level " + roman(heart.level) + ").");
        plugin.getServer().broadcast(MM.deserialize("<dark_red><b>☠ " + raider.getName() + " cracked " + ownerName(heart)
                + "'s Fortress Heart!</b> <gray>Stole " + money + ". The Heart is now level " + roman(heart.level) + "."));
    }

    private int needed(Heart heart) {
        return rules().crackSeconds(heart.level, plugin.getServer().getPlayer(heart.owner) != null);
    }

    private void hide(Crack crack) {
        plugin.getServer().getOnlinePlayers().forEach(p -> p.hideBossBar(crack.bar));
    }

    public boolean beingCracked(Heart heart) {
        return cracks.containsKey(heart);
    }

    // ---------------------------------------------------------------- treasury

    /** 10% of everything a player with a Heart earns goes into its Treasury (not /pay transfers or admin /eco). */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBalance(UserBalanceUpdateEvent event) {
        Player player = event.getPlayer();
        UserBalanceUpdateEvent.Cause cause = event.getCause();
        if (payingOut || player == null || cause == UserBalanceUpdateEvent.Cause.COMMAND_PAY || cause == UserBalanceUpdateEvent.Cause.COMMAND_ECO) {
            return;
        }
        Heart heart = store.of(player.getUniqueId());
        BigDecimal gained = event.getNewBalance().subtract(event.getOldBalance());
        if (heart == null || gained.signum() <= 0) {
            return;
        }
        double cut = Math.floor(gained.doubleValue() * rules().autoDepositPercent() / 100); // whole dollars only
        if (cut > 0) {
            event.setNewBalance(event.getNewBalance().subtract(BigDecimal.valueOf(cut)));
            heart.treasury += cut;
            dirty = true;
        }
    }

    /** Runs a deposit that must not be split into the player's Treasury (gifts like Starter Journey rewards). */
    public void untaxed(Runnable deposit) {
        payingOut = true;
        try {
            deposit.run();
        } finally {
            payingOut = false;
        }
    }

    /** Pays money from a Heart's Treasury to its owner. False if not allowed right now. */
    public String withdraw(Player player, Heart heart, double amount) {
        amount = Math.floor(amount);
        PlayerData data = GriefPrevention.instance.dataStore.getPlayerData(player.getUniqueId());
        if (data.inPvpCombat() || beingCracked(heart)) {
            return "<red>You can't withdraw while in combat or while your Heart is being cracked.";
        }
        if (heartAt(player.getLocation()) != heart && raiderInside(heart)) { // /heart works from anywhere: no emptying it the moment raiders break in
            return "<red>Raiders are inside this base. Go to your Heart to withdraw.";
        }
        if (amount <= 0 || amount > heart.treasury || plugin.economy() == null) {
            return "<red>The Treasury only holds " + format(heart.treasury) + ".";
        }
        heart.treasury -= amount;
        store.save();
        payingOut = true;
        try {
            plugin.economy().depositPlayer(player, amount);
        } finally {
            payingOut = false;
        }
        syncClaimBonus(heart.owner); // a richer Heart may be the main one now
        return "<green>Withdrew " + format(amount) + " from your Treasury.";
    }

    public String deposit(Player player, Heart heart, double amount) {
        amount = Math.floor(amount);
        if (amount <= 0 || plugin.economy() == null || !plugin.economy().has(player, amount)
                || !plugin.economy().withdrawPlayer(player, amount).transactionSuccess()) {
            return "<red>You don't have " + format(amount) + ".";
        }
        heart.treasury += amount;
        store.save();
        syncClaimBonus(heart.owner);
        return "<green>Deposited " + format(amount) + " into your Treasury.";
    }

    /** Owner picks their Heart up: Treasury is paid out, the block becomes an item that keeps its level. */
    public void pickUp(Player player, Heart heart) {
        if (beingCracked(heart) || GriefPrevention.instance.dataStore.getPlayerData(player.getUniqueId()).inPvpCombat()) {
            player.sendMessage(MM.deserialize("<red>Not while in combat or while your Heart is being cracked."));
            return;
        }
        if (heart.treasury > 0) {
            player.sendMessage(MM.deserialize(withdraw(player, heart, heart.treasury)));
        }
        takeShards(player, heart);
        heart.level = Math.max(1, heart.level);
        removeClaimBonus(heart);
        store.remove(heart);
        syncClaimBonus(heart.owner); // another Heart may be the main one now
        heart.block().setType(org.bukkit.Material.AIR);
        player.getInventory().addItem(heartItem(heart.level)).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        player.sendMessage(MM.deserialize("<gold>Fortress Heart picked up (level " + roman(heart.level) + ")."));
    }

    /** Hands the Star Shards found by Star Shard Spawners to the owner. */
    public String takeShards(Player player, Heart heart) {
        if (heart.starShards <= 0) {
            return "<gray>No Star Shards stored. Star Shard Spawners put the ones they find here.";
        }
        int shards = heart.starShards;
        heart.starShards = 0;
        store.save();
        player.getInventory().addItem(plugin.items().create(CustomItem.STAR_SHARD, shards))
                .values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        return "<light_purple>Took " + shards + " Star Shard" + (shards == 1 ? "" : "s") + " from your Heart.";
    }

    // ---------------------------------------------------------------- bonuses

    /** Own level plus friends' Hearts within range. */
    public int effectiveLevel(Heart heart) {
        HeartRules rules = rules();
        int range = rules.resonanceRange();
        int nearby = 0;
        for (UUID friend : plugin.friends().allies(heart.owner)) {
            boolean near = store.allOf(friend).stream().anyMatch(other -> other.location.getWorld() == heart.location.getWorld()
                    && other.location.distanceSquared(heart.location) <= (double) range * range);
            if (near) {
                nearby++; // one per friend, however many Hearts they have there
            }
        }
        return rules.effectiveLevel(heart.level, nearby);
    }

    public int resonance(Heart heart) {
        return effectiveLevel(heart) - heart.level;
    }

    /** Hearth aura: Regeneration I (and Haste I from effective level 3) for the owner and friends in the owner's claim, also mid-fight. */
    private void auraTick() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            Heart heart = heartAt(player.getLocation());
            if (heart == null || !(heart.owner.equals(player.getUniqueId()) || plugin.friends().allies(heart.owner).contains(player.getUniqueId()))) {
                continue;
            }
            player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 60, 0, true, false, true));
            if (effectiveLevel(heart) >= 3) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 60, 0, true, false, true));
            }
        }
    }

    private void minuteTick() {
        long now = System.currentTimeMillis();
        HeartRules rules = rules();
        for (Heart heart : store.all()) {
            // Only the main Heart earns interest (else every extra claim's Heart would add another daily cap).
            // Whole dollars only: the clock keeps running until at least $1 has built up.
            double interest = isMain(heart) ? Math.floor(rules.interest(heart.treasury, now - heart.interestAt)) : 0;
            if (interest >= 1 || heart.treasury <= 0 || !isMain(heart)) {
                heart.treasury += interest;
                heart.interestAt = now;
            }
        }
        store.all().stream().map(heart -> heart.owner).distinct().toList().forEach(this::syncClaimBonus);
        if (plugin.getServer().getPluginManager().isPluginEnabled("SmartSpawner")) {
            HeartSpawners.apply(this, plugin.getConfig().getLong("heart.spawner-base-delay-ticks", 500));
        }
        store.save();
        dirty = false;
    }

    /** For changes made outside this class (the Crown's treasury income). */
    public void markDirty() {
        dirty = true;
    }

    public void saveIfDirty() {
        if (dirty) {
            store.save();
        }
    }

    /** The owner's main Heart (highest level, then richest): only it gives claim blocks and earns interest. */
    public boolean isMain(Heart heart) {
        return store.of(heart.owner) == heart;
    }

    /**
     * Claim blocks: claim-blocks-per-level x effective level of the owner's main Heart only (one Heart per claim would
     * otherwise stack bonuses with every small claim), kept in GriefPrevention's bonus by the difference.
     */
    private void syncClaimBonus(UUID owner) {
        for (Heart heart : store.allOf(owner)) {
            int wanted = isMain(heart) ? rules().claimBlocksPerLevel() * effectiveLevel(heart) : 0;
            adjustBonus(heart, wanted - heart.claimBonusApplied);
            heart.claimBonusApplied = wanted;
        }
    }

    private void removeClaimBonus(Heart heart) {
        adjustBonus(heart, -heart.claimBonusApplied);
        heart.claimBonusApplied = 0;
    }

    private static void adjustBonus(Heart heart, int delta) {
        if (delta == 0) {
            return;
        }
        PlayerData data = GriefPrevention.instance.dataStore.getPlayerData(heart.owner);
        data.setBonusClaimBlocks(data.getBonusClaimBlocks() + delta);
        GriefPrevention.instance.dataStore.savePlayerData(heart.owner, data);
    }

    /** Sanctuary: no hostile mobs spawn naturally in a claim whose owner has a Heart (owner can switch it off). */
    @EventHandler(ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (event.getEntity() instanceof Monster && event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL) {
            Heart heart = heartAt(event.getLocation());
            if (heart != null && heart.noHostileMobs) {
                event.setCancelled(true);
            }
        }
    }

    public void toggleHostileMobs(Heart heart) {
        heart.noHostileMobs = !heart.noHostileMobs;
        store.save();
    }

    /** Respawn at your Heart unless you have a bed or anchor. */
    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Heart heart = store.of(event.getPlayer().getUniqueId());
        if (heart == null || event.isBedSpawn() || event.isAnchorSpawn()) {
            return;
        }
        Block spot = heart.block().getRelative(0, 1, 0);
        for (int i = 0; i < 6 && !(spot.isPassable() && spot.getRelative(0, 1, 0).isPassable()); i++) {
            spot = spot.getRelative(0, 1, 0);
        }
        event.setRespawnLocation(spot.getLocation().add(0.5, 0, 0.5));
    }

    /** Warden's eye: owner and friends are told when someone who isn't trusted walks into a Heart's claim. */
    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getFrom().getBlockX() != event.getTo().getBlockX() || event.getFrom().getBlockZ() != event.getTo().getBlockZ()) {
            entered(event.getPlayer(), event.getFrom(), event.getTo());
        }
    }

    /** Teleporting in (e.g. /tpa to a friend of a friend) counts too. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(org.bukkit.event.player.PlayerTeleportEvent event) {
        entered(event.getPlayer(), event.getFrom(), event.getTo());
    }

    private void entered(Player player, Location from, Location target) {
        Claim to = GriefPrevention.instance.dataStore.getClaimAt(target, false, null);
        if (to == null || to == GriefPrevention.instance.dataStore.getClaimAt(from, false, to) || to.getOwnerID() == null) {
            return;
        }
        Heart heart = heartIn(to);
        if (heart == null || isAlly(player, heart) || to.checkPermission(player, ClaimPermission.Build, null) == null) {
            return;
        }
        String key = heart.owner + ":" + player.getUniqueId();
        long now = System.currentTimeMillis();
        if (intruderAlerts.getOrDefault(key, 0L) > now) {
            return;
        }
        intruderAlerts.put(key, now + 60_000L);
        alertAllies(heart, "<yellow>👁 " + player.getName() + " entered " + ownerName(heart) + "'s claim near <white>" + coords(target));
    }

    // ---------------------------------------------------------------- helpers

    /** True if a player who isn't the owner or one of their allies stands in this Heart's claim. */
    private boolean raiderInside(Heart heart) {
        Set<UUID> allies = plugin.friends().allies(heart.owner);
        for (Player other : plugin.getServer().getOnlinePlayers()) {
            if (other.getGameMode() != org.bukkit.GameMode.SPECTATOR && !other.getUniqueId().equals(heart.owner) && !allies.contains(other.getUniqueId()) && heartAt(other.getLocation()) == heart) {
                return true;
            }
        }
        return false;
    }

    /** The Heart of the claim at this spot (each claim has at most one), or null. */
    public @Nullable Heart heartAt(Location location) {
        Claim claim = GriefPrevention.instance.dataStore.getClaimAt(location, false, null);
        return claim == null ? null : heartIn(claim);
    }

    /** The Heart inside this claim (subdivisions count as their whole claim). */
    public @Nullable Heart heartIn(Claim claim) {
        Claim top = claim.parent != null ? claim.parent : claim;
        if (top.getOwnerID() == null) {
            return null;
        }
        for (Heart heart : store.allOf(top.getOwnerID())) {
            if (top.contains(heart.location, true, false)) {
                return heart;
            }
        }
        return null;
    }

    /** Owner or friend of the owner. */
    public boolean isAlly(Player player, Heart heart) {
        return heart.owner.equals(player.getUniqueId()) || plugin.friends().allies(heart.owner).contains(player.getUniqueId());
    }

    private void alertAllies(Heart heart, String message) {
        Player owner = plugin.getServer().getPlayer(heart.owner);
        if (owner != null) {
            owner.sendMessage(MM.deserialize(message));
            owner.playSound(owner, Sound.BLOCK_BELL_USE, 1f, 0.6f);
        }
        for (UUID friend : plugin.friends().allies(heart.owner)) {
            Player online = plugin.getServer().getPlayer(friend);
            if (online != null) {
                online.sendMessage(MM.deserialize(message));
            }
        }
    }

    public String ownerName(Heart heart) {
        String name = plugin.getServer().getOfflinePlayer(heart.owner).getName();
        return name == null ? "someone" : name;
    }

    public String format(double money) {
        return plugin.economy() == null ? String.valueOf(money) : plugin.economy().format(money);
    }

    static String coords(Location at) {
        return at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ();
    }

    public static String duration(long millis) {
        long minutes = Math.max(0, millis / 60_000);
        return minutes >= 60 ? (minutes / 60) + "h " + (minutes % 60) + "m" : minutes + "m";
    }

    /** Pays the next level's cost (money, materials, Star Shards) and raises the level. Returns the message. */
    public String upgrade(Player player, Heart heart) {
        HeartRules rules = rules();
        HeartRules.Upgrade cost = rules.upgradeTo(heart.level + 1);
        if (heart.level >= rules.maxLevel() || cost == null) {
            return "<gray>Your Heart is already at the highest level.";
        }
        var inventory = player.getInventory();
        for (var entry : cost.materials().entrySet()) {
            if (!inventory.containsAtLeast(ItemStack.of(entry.getKey()), entry.getValue())) {
                return "<red>You need " + entry.getValue() + "x " + entry.getKey().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ') + ".";
            }
        }
        int shards = 0;
        for (ItemStack stack : inventory.getContents()) {
            if (plugin.items().of(stack) == CustomItem.STAR_SHARD) {
                shards += stack.getAmount();
            }
        }
        if (shards < cost.starShards()) {
            return "<red>You need " + cost.starShards() + " Star Shards (win a Starfall, or take the ones your Star Shard Spawners found).";
        }
        if (plugin.economy() == null || !plugin.economy().has(player, cost.money())) {
            return "<red>You need " + format(cost.money()) + ".";
        }
        plugin.economy().withdrawPlayer(player, cost.money());
        cost.materials().forEach((material, amount) -> inventory.removeItem(ItemStack.of(material, amount)));
        int left = cost.starShards();
        for (ItemStack stack : inventory.getContents()) {
            if (left > 0 && plugin.items().of(stack) == CustomItem.STAR_SHARD) {
                int take = Math.min(left, stack.getAmount());
                stack.subtract(take);
                left -= take;
            }
        }
        heart.level++;
        store.save();
        if (heart.level >= 5) {
            plugin.titles().award(player.getUniqueId(), io.github.andrew_pavlov_ua.fortfall.titles.Titles.Kind.FORTRESS_LORD);
        }
        syncClaimBonus(heart.owner);
        player.playSound(player, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        plugin.cases().heartUpgraded(player, heart.level);
        return "<gold><b>Fortress Heart upgraded to level " + roman(heart.level) + "!";
    }

    public static String roman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(level);
        };
    }
}
