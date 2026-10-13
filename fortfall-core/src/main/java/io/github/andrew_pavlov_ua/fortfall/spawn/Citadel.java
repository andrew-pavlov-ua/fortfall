package io.github.andrew_pavlov_ua.fortfall.spawn;

import com.earth2me.essentials.spawn.IEssentialsSpawn;
import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.papermc.paper.event.entity.EntityInsideBlockEvent;
import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.CreateClaimResult;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The capital: lives in its own void world ({@value #WORLD}), so survival worlds can be reset without touching it.
 * Built from code on first start (and whenever the design version changes), then made the spawn point and an admin
 * claim. Kiosk shrines open menus, the portal in the keep sends players on /rtp. State lives in spawn.yml.
 */
public final class Citadel implements Listener {
    public static final String WORLD = "fortfall_spawn";
    static final int FLOOR = 100;
    private static final int VERSION = 9; // bump when CitadelBuilder changes, so live servers rebuild on the next start
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final FortfallPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private final NamespacedKey tag;
    private final NamespacedKey boardTag;
    private final NamespacedKey kioskTag;
    private final Map<UUID, Long> portalUse = new HashMap<>();
    private final Map<UUID, Long> kioskUse = new HashMap<>();
    private float spin;

    public Citadel(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "spawn.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
        this.tag = new NamespacedKey(plugin, "capital");
        this.boardTag = new NamespacedKey(plugin, "citadel_board");
        this.kioskTag = new NamespacedKey(plugin, "kiosk");
        World world = world();
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.PVP, false);
        world.setGameRule(GameRules.MOB_GRIEFING, false);
        // First tick after startup: GriefPrevention and EssentialsSpawn are ready by then.
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (data.getInt("version") < VERSION || world.getBlockAt(0, FLOOR, 0).isEmpty()) {
                plugin.getLogger().info(build());
            } else if (GriefPrevention.instance.dataStore.getClaimAt(spawnPoint(), true, null) == null) {
                // GriefPrevention loads claims before this world exists, so it skips the capital's claim: make it again.
                // shortcut: deletes GP's flat-file claim by path; needs a change if GP is switched to a database.
                long old = data.getLong("claim-id", -1);
                if (old >= 0) {
                    new File(plugin.getDataFolder().getParentFile(), "GriefPreventionData/ClaimData/" + old + ".yml").delete();
                }
                plugin.getLogger().info(claim(world));
                save();
            }
        });
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::spinIcons, 40L, 10L);
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            World w = Bukkit.getWorld(WORLD);
            if (w != null) {
                w.getEntitiesByClass(org.bukkit.entity.Villager.class).stream().filter(v -> v.getY() < FLOOR - 20)
                        .forEach(v -> v.teleport(spawnPoint().clone().add(0, 0, 3)));
            }
        }, 400L, 200L);
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> Leaderboards.update(plugin, this), 300L, 6000L);
        // Over the RTP portal: where the next/current Star is, for players heading out.
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> board("starfall", 0, 15.5, 0,
                "<light_purple><b>☄ STARFALL</b>\n<gray>" + plugin.starfall().status()), 100L, 200L);
    }

    /** The spawn world; created (empty void) on first use. */
    public World world() {
        World world = Bukkit.getWorld(WORLD);
        if (world != null) {
            return world;
        }
        return new WorldCreator(WORLD).environment(World.Environment.NORMAL).generator(new VoidGenerator())
                .generateStructures(false).createWorld();
    }

    /** Nothing but air; one moody biome everywhere. */
    private static final class VoidGenerator extends ChunkGenerator {
        @Override
        public BiomeProvider getDefaultBiomeProvider(@NotNull WorldInfo info) {
            return new BiomeProvider() {
                @Override
                public @NotNull Biome getBiome(@NotNull WorldInfo worldInfo, int x, int y, int z) {
                    return Biome.DARK_FOREST;
                }

                @Override
                public @NotNull List<Biome> getBiomes(@NotNull WorldInfo worldInfo) {
                    return List.of(Biome.DARK_FOREST);
                }
            };
        }
    }

    /** The middle of the keep at floor level, or null while the spawn world isn't loaded. */
    public @Nullable Location centre() {
        World world = Bukkit.getWorld(WORLD);
        return world == null ? null : new Location(world, 0, FLOOR, 0);
    }

    /** (Re)builds the whole capital, a few seconds of server lag. */
    public String build() {
        World world = world();
        removeOld();
        long started = System.currentTimeMillis();
        new CitadelBuilder(world, FLOOR).build();
        world.setTime(12300); // frozen at sunset: red sky behind the keep
        data.set("version", VERSION);
        data.set("stamp", started);
        addHolograms();
        Townsfolk.populate(world, FLOOR, this::mark);
        Location spawn = spawnPoint();
        world.setSpawnLocation(spawn);
        Plugin essentialsSpawn = Bukkit.getPluginManager().getPlugin("EssentialsSpawn");
        if (essentialsSpawn instanceof IEssentialsSpawn spawns) {
            spawns.setSpawn(spawn, "default"); // /spawn, first join and respawn
        }
        String claim = claim(world);
        save();
        return "Capital built in " + (System.currentTimeMillis() - started) + " ms. " + claim;
    }

    public Location spawnPoint() {
        return new Location(world(), 0.5, FLOOR + 1, CitadelBuilder.SPAWN_DZ + 0.5, 180f, -8f);
    }

    /** The whole island becomes an admin claim: no building, no raids. */
    private String claim(World world) {
        int r = CitadelBuilder.CLEAR;
        CreateClaimResult result = GriefPrevention.instance.dataStore.createClaim(world, -r, r,
                FLOOR - CitadelBuilder.DEPTH - 20, world.getMaxHeight() - 1, -r, r, null, null, null, null);
        if (!result.succeeded || result.claim == null) {
            return "Could not create the admin claim (another claim overlaps): make one with /adminclaims.";
        }
        data.set("claim-id", result.claim.getID());
        return "Admin claim #" + result.claim.getID() + " protects it.";
    }

    /** Loaded holograms and the old claim go now; holograms in unloaded chunks go when they load (stamp mismatch). */
    private void removeOld() {
        Location c = centre();
        if (c != null) {
            c.getWorld().getNearbyEntities(c, CitadelBuilder.CLEAR, 120, CitadelBuilder.CLEAR, e -> e.getPersistentDataContainer().has(tag)).forEach(Entity::remove);
        }
        long id = data.getLong("claim-id", -1);
        Claim claim = id < 0 ? null : GriefPrevention.instance.dataStore.getClaim(id);
        if (claim != null) {
            GriefPrevention.instance.dataStore.deleteClaim(claim);
        }
        data.set("claim-id", null);
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        if (!WORLD.equals(event.getWorld().getName())) {
            return;
        }
        long stamp = data.getLong("stamp");
        for (Entity entity : event.getEntities()) {
            Long own = entity.getPersistentDataContainer().get(tag, PersistentDataType.LONG);
            if (own != null && own != stamp) {
                entity.remove();
            }
        }
    }

    private void addHolograms() {
        Location c = centre();
        if (c == null) {
            return;
        }
        int front = CitadelBuilder.KEEP + 2;
        text(c, 0, 17.5, front, "<gradient:#ff3b1f:#ffb000><b>⚔ FORTFALL ⚔</b></gradient>", 8f);
        text(c, 0, 16, front, "<gray>Build it. Defend it. <red><i>Or watch it fall.", 2.4f);
        text(c, 0, 3.6, CitadelBuilder.SPAWN_DZ - 5, String.join("\n",
                "<gold><b>Welcome to the capital of FORTFALL!</b>",
                "<gray>Claim land with a <yellow>golden shovel</yellow>, raid others with <red>TNT</red>.",
                "<gray>Click the glowing shrines, or type <yellow>/menu</yellow>. Cases: the vaults by the portal.",
                "<gray>Ready? Walk into the <light_purple>portal inside the keep</light_purple>."), 1.1f);
        text(c, 0, 13.2, 0, "<light_purple><b>✦ RANDOM TELEPORT ✦</b>\n<gray>Walk into the portal", 2f);
        for (CaseVault vault : CaseVault.ALL) {
            text(c, vault.dx(), 3.6, vault.dz(), "<b>🗝</b> " + vault.type().display() + "\n<gray>Right-click the vault", 1.2f);
        }
        for (Kiosk kiosk : Kiosk.ALL) {
            text(c, kiosk.dx(), 5.3, kiosk.dz(), kiosk.color() + "<b>" + kiosk.title() + "</b>\n<gray>Right-click", 1.4f);
            Location at = c.clone().add(kiosk.dx() + 0.5, 3.9, kiosk.dz() + 0.5);
            at.getWorld().spawn(at, ItemDisplay.class, d -> {
                d.setItemStack(ItemStack.of(kiosk.icon()));
                d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(1.7f), new AxisAngle4f()));
                d.setBrightness(new Display.Brightness(15, 15));
                d.setGlowing(true);
                d.setGlowColorOverride(Color.fromRGB(0xFFB000));
                mark(d);
            });
            // A hitbox around the whole shrine: clicking the floating icon works too.
            at.getWorld().spawn(c.clone().add(kiosk.dx() + 0.5, 1, kiosk.dz() + 0.5), Interaction.class, i -> {
                i.setInteractionWidth(2.6f);
                i.setInteractionHeight(4f);
                i.setResponsive(true);
                i.getPersistentDataContainer().set(kioskTag, PersistentDataType.STRING, kiosk.command());
                mark(i);
            });
        }
    }

    /** Redraws the spawn leaderboards now (after a store purchase, say) instead of at the next refresh. */
    public void refreshBoards() {
        Leaderboards.update(plugin, this);
    }

    /** The Crown leaderboard, on the plaza south-west of the keep (the Crown keeps it up to date). */
    public void board(String text) {
        board("crown", -21, 6, 21, text);
    }

    /** A hologram identified by key that is updated in place (created if missing). */
    void board(String key, double dx, double dy, double dz, String text) {
        Location c = centre();
        if (c == null || !c.getWorld().isChunkLoaded((int) Math.floor(dx) >> 4, (int) Math.floor(dz) >> 4)) {
            return;
        }
        for (TextDisplay display : c.getNearbyEntitiesByType(TextDisplay.class, 40)) {
            if (key.equals(display.getPersistentDataContainer().get(boardTag, PersistentDataType.STRING))) {
                display.text(MM.deserialize(text));
                return;
            }
        }
        text(c, dx, dy, dz, text, 1.3f).getPersistentDataContainer().set(boardTag, PersistentDataType.STRING, key);
    }

    private TextDisplay text(Location c, double dx, double dy, double dz, String text, float scale) {
        Location at = c.clone().add(dx + 0.5, dy, dz + 0.5);
        return at.getWorld().spawn(at, TextDisplay.class, d -> {
            d.text(MM.deserialize(text));
            d.setBillboard(Display.Billboard.CENTER);
            d.setAlignment(TextDisplay.TextAlignment.CENTER);
            d.setShadowed(true);
            d.setDefaultBackground(false);
            d.setBackgroundColor(Color.fromARGB(90, 0, 0, 0));
            d.setViewRange(4f); // the keep's title is read from across the city
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(scale), new AxisAngle4f()));
            mark(d);
        });
    }

    private void mark(Entity entity) {
        entity.getPersistentDataContainer().set(tag, PersistentDataType.LONG, data.getLong("stamp"));
        entity.setPersistent(true);
    }

    private void spinIcons() {
        Location c = centre();
        if (c == null || !c.getWorld().isChunkLoaded(0, 0) || c.getWorld().getPlayerCount() == 0) {
            return;
        }
        spin = (spin + 0.5f) % (float) (Math.PI * 2);
        for (ItemDisplay display : c.getNearbyEntitiesByType(ItemDisplay.class, 30)) {
            if (display.getPersistentDataContainer().has(tag)) {
                display.setInterpolationDelay(0);
                display.setInterpolationDuration(10);
                display.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(spin, 0, 1, 0), new Vector3f(1.7f), new AxisAngle4f()));
                display.getWorld().spawnParticle(Particle.ENCHANT, display.getLocation(), 6, 0.5, 0.6, 0.5, 0.8);
            }
        }
    }

    /** Java players click the shrine's hitbox (right or left click). */
    @EventHandler
    public void onKioskEntity(PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof org.bukkit.entity.Villager villager && villager.getPersistentDataContainer().has(tag)) {
            event.setCancelled(true); // townsfolk talk, they don't trade
            if (event.getHand() == EquipmentSlot.HAND) {
                String name = villager.customName() == null ? "Villager" : net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(villager.customName());
                event.getPlayer().sendMessage(MM.deserialize("<yellow>" + name + ":</yellow> <white>"
                        + Townsfolk.LINES.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(Townsfolk.LINES.size()))));
                villager.shakeHead();
            }
            return;
        }
        String command = event.getRightClicked().getPersistentDataContainer().get(kioskTag, PersistentDataType.STRING);
        if (command != null) {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND) {
                open(event.getPlayer(), command);
            }
        }
    }

    @EventHandler
    public void onKioskHit(PrePlayerAttackEntityEvent event) {
        String command = event.getAttacked().getPersistentDataContainer().get(kioskTag, PersistentDataType.STRING);
        if (command != null) {
            event.setCancelled(true);
            open(event.getPlayer(), command);
        }
    }

    /** Bedrock players (no hitbox entities there) click the shrine's blocks instead; either button works. */
    @EventHandler(priority = EventPriority.LOW)
    public void onKiosk(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (block == null || event.getHand() != EquipmentSlot.HAND || !WORLD.equals(block.getWorld().getName())
                || event.getAction() != Action.RIGHT_CLICK_BLOCK && event.getAction() != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        int dy = block.getY() - FLOOR;
        if (dy < 1 || dy > 2) {
            return;
        }
        for (CaseVault vault : CaseVault.ALL) {
            if (Math.abs(block.getX() - vault.dx()) <= 1 && Math.abs(block.getZ() - vault.dz()) <= 1) {
                event.setCancelled(true); // never the vanilla vault
                if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
                    plugin.cases().use(event.getPlayer(), vault.type());
                }
                return;
            }
        }
        for (Kiosk kiosk : Kiosk.ALL) {
            if (Math.abs(block.getX() - kiosk.dx()) <= 1 && Math.abs(block.getZ() - kiosk.dz()) <= 1) {
                event.setCancelled(true);
                open(event.getPlayer(), kiosk.command());
                return;
            }
        }
    }

    private void open(Player player, String command) {
        long now = System.currentTimeMillis();
        if (kioskUse.getOrDefault(player.getUniqueId(), 0L) > now) {
            return;
        }
        kioskUse.put(player.getUniqueId(), now + 400);
        player.playSound(player, Sound.UI_BUTTON_CLICK, 1f, 1f);
        player.chat("/" + command);
    }

    /** The keep's portal never leads to the Nether: walking in starts /rtp into the survival world instead. */
    @EventHandler
    public void onPortalTouch(EntityInsideBlockEvent event) {
        Block block = event.getBlock();
        if (block.getType() != Material.NETHER_PORTAL || !WORLD.equals(block.getWorld().getName())) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        long now = System.currentTimeMillis();
        if (portalUse.getOrDefault(player.getUniqueId(), 0L) > now) {
            return;
        }
        portalUse.put(player.getUniqueId(), now + 3000);
        player.playSound(player, Sound.BLOCK_PORTAL_TRIGGER, 0.4f, 1.6f);
        Location before = player.getLocation();
        player.chat("/rtp");
        // Still standing in the portal a moment later (cooldown, combat...): step them back out.
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && player.getWorld() == before.getWorld() && player.getLocation().distanceSquared(before) < 4) {
                player.setVelocity(new Vector(0, 0.35, before.getZ() < 0 ? -0.7 : 0.7));
            }
        }, 20L);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent event) {
        if (WORLD.equals(event.getFrom().getWorld().getName())) {
            event.setCancelled(true);
        }
    }

    // ---------------------------------------------------------------- protection
    // The whole spawn world is off limits except to fortfall.spawn.build (Admin and Owner). This doesn't rely on the
    // admin claim alone: GriefPrevention lets anyone with griefprevention.ignoreclaims (Mods) build in admin claims.

    private boolean locked(Player player, World world) {
        return WORLD.equals(world.getName()) && !player.hasPermission("fortfall.spawn.build");
    }

    private void deny(Player player) {
        player.sendActionBar(MM.deserialize("<red>The capital is protected: only Admins can change it."));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreak(org.bukkit.event.block.BlockBreakEvent event) {
        if (locked(event.getPlayer(), event.getBlock().getWorld())) {
            event.setCancelled(true);
            deny(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlace(org.bukkit.event.block.BlockPlaceEvent event) {
        if (locked(event.getPlayer(), event.getBlock().getWorld())) {
            event.setCancelled(true);
            deny(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBucket(org.bukkit.event.player.PlayerBucketEmptyEvent event) {
        if (locked(event.getPlayer(), event.getBlock().getWorld())) {
            event.setCancelled(true);
            deny(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onFill(org.bukkit.event.player.PlayerBucketFillEvent event) {
        if (locked(event.getPlayer(), event.getBlock().getWorld())) {
            event.setCancelled(true);
            deny(event.getPlayer());
        }
    }

    /** Item frames, paintings: not even Mods can knock them off. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onHanging(org.bukkit.event.hanging.HangingBreakByEntityEvent event) {
        if (WORLD.equals(event.getEntity().getWorld().getName())
                && !(event.getRemover() instanceof Player player && player.hasPermission("fortfall.spawn.build"))) {
            event.setCancelled(true);
        }
    }

    /** Nothing explodes the capital: no TNT, creepers or charges. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onExplode(org.bukkit.event.entity.EntityExplodeEvent event) {
        if (WORLD.equals(event.getEntity().getWorld().getName())) {
            event.blockList().clear();
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBlockExplode(org.bukkit.event.block.BlockExplodeEvent event) {
        if (WORLD.equals(event.getBlock().getWorld().getName())) {
            event.blockList().clear();
        }
    }

    /** First join: straight into the capital (the survival world's spawn is just wilderness). */
    @EventHandler
    public void onFirstSpawn(AsyncPlayerSpawnLocationEvent event) {
        World world = Bukkit.getWorld(WORLD);
        if (event.isNewPlayer() && world != null) {
            event.setSpawnLocation(new Location(world, 0.5, FLOOR + 1, CitadelBuilder.SPAWN_DZ + 0.5, 180f, -8f));
        }
    }

    /** Jumped off the island: back to spawn before the void gets them. */
    @EventHandler(ignoreCancelled = true)
    public void onFall(PlayerMoveEvent event) {
        if (event.getTo().getY() < FLOOR - CitadelBuilder.DEPTH - 30 && WORLD.equals(event.getTo().getWorld().getName())) {
            event.getPlayer().setFallDistance(0);
            event.getPlayer().teleportAsync(spawnPoint());
        }
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save spawn.yml: " + exception.getMessage());
        }
    }

    /** Renders the capital to PNGs (isometric + top-down) in the plugin folder, for checking a build without a client. */
    public String preview() {
        Location c = centre();
        if (c == null) {
            return "No capital yet.";
        }
        try {
            SpawnPreview.render(c, CitadelBuilder.ISLAND + 22, plugin.getDataFolder()); // + the airship moored off the east edge
            return "Saved spawn-iso.png, spawn-iso-north.png and spawn-top.png in plugins/FortfallCore.";
        } catch (IOException exception) {
            return "Preview failed: " + exception.getMessage();
        }
    }
}
