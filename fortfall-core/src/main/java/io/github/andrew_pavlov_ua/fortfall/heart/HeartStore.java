package io.github.andrew_pavlov_ua.fortfall.heart;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/** Placed Fortress Hearts, one per claim (a player can have several), saved in hearts.yml on every change. */
public final class HeartStore {

    /** One placed Heart. Mutable; call {@link HeartStore#save()} after changing it. */
    public static final class Heart {
        public final UUID owner;
        public final Location location;
        public int level;
        public double treasury;
        public long shieldUntil;
        public long interestAt;
        public int claimBonusApplied; // claim blocks this Heart currently adds to the owner (GriefPrevention bonus)
        public int starShards; // found by Star Shard Spawners, taken out from the Heart menu
        public boolean noHostileMobs = true; // owner can switch the mob-spawn block off in the Heart menu

        Heart(UUID owner, Location location, int level) {
            this.owner = owner;
            this.location = location;
            this.level = level;
            this.interestAt = System.currentTimeMillis();
        }

        public Block block() {
            return location.getBlock();
        }
    }

    private final JavaPlugin plugin;
    private final File file;
    private final Map<Block, Heart> byBlock = new HashMap<>();
    private final YamlConfiguration unloaded = new YamlConfiguration(); // Hearts in worlds that aren't loaded: kept as they are

    public HeartStore(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "hearts.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (String key : yaml.getKeys(false)) {
            ConfigurationSection s = yaml.getConfigurationSection(key);
            World world = Bukkit.getWorld(s.getString("world", "world"));
            if (world == null) {
                unloaded.set(key, s); // saved back untouched, so a missing or renamed world never wipes its Hearts
                continue;
            }
            // older files keyed each Heart by its owner (one per player); now the owner is a field
            Heart heart = new Heart(UUID.fromString(s.getString("owner", key)), new Location(world, s.getInt("x"), s.getInt("y"), s.getInt("z")), s.getInt("level", 1));
            heart.treasury = s.getDouble("treasury");
            heart.shieldUntil = s.getLong("shield-until");
            heart.interestAt = s.getLong("interest-at", System.currentTimeMillis());
            heart.claimBonusApplied = s.getInt("claim-bonus");
            heart.noHostileMobs = s.getBoolean("no-hostile-mobs", true);
            heart.starShards = s.getInt("star-shards");
            put(heart);
        }
    }

    /** Highest level, then richest: how a player's main Heart is picked. */
    static final java.util.Comparator<Heart> STRONGEST = java.util.Comparator.comparingInt((Heart h) -> h.level).thenComparingDouble(h -> h.treasury);

    /** The player's main Heart: the one the Crown, stats, income, interest, claim blocks and respawn use. */
    public @Nullable Heart of(UUID owner) {
        return byBlock.values().stream().filter(h -> h.owner.equals(owner)).max(STRONGEST).orElse(null);
    }

    /** Every Heart the player owns, one per claim. */
    public java.util.List<Heart> allOf(UUID owner) {
        return byBlock.values().stream().filter(h -> h.owner.equals(owner)).toList();
    }

    public @Nullable Heart at(Block block) {
        return byBlock.get(block);
    }

    public Collection<Heart> all() {
        return byBlock.values();
    }

    public Heart create(UUID owner, Location location, int level) {
        Heart heart = new Heart(owner, location.toBlockLocation(), level);
        put(heart);
        save();
        return heart;
    }

    public void remove(Heart heart) {
        byBlock.remove(heart.block());
        save();
    }

    private void put(Heart heart) {
        byBlock.put(heart.block(), heart);
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        unloaded.getKeys(false).forEach(key -> yaml.set(key, unloaded.get(key)));
        for (Heart heart : byBlock.values()) {
            ConfigurationSection s = yaml.createSection(heart.location.getWorld().getName() + "_" + heart.location.getBlockX() + "_"
                    + heart.location.getBlockY() + "_" + heart.location.getBlockZ());
            s.set("owner", heart.owner.toString());
            s.set("world", heart.location.getWorld().getName());
            s.set("x", heart.location.getBlockX());
            s.set("y", heart.location.getBlockY());
            s.set("z", heart.location.getBlockZ());
            s.set("level", heart.level);
            s.set("treasury", heart.treasury);
            s.set("shield-until", heart.shieldUntil);
            s.set("interest-at", heart.interestAt);
            s.set("claim-bonus", heart.claimBonusApplied);
            s.set("no-hostile-mobs", heart.noHostileMobs);
            s.set("star-shards", heart.starShards);
        }
        try {
            yaml.save(file);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not save hearts.yml", exception);
        }
    }
}
