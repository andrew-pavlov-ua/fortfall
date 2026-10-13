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

/** Placed Fortress Hearts, one per player, saved in hearts.yml on every change. */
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
    private final Map<UUID, Heart> byOwner = new HashMap<>();
    private final Map<Block, Heart> byBlock = new HashMap<>();

    public HeartStore(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "hearts.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (String key : yaml.getKeys(false)) {
            ConfigurationSection s = yaml.getConfigurationSection(key);
            World world = Bukkit.getWorld(s.getString("world", "world"));
            if (world == null) {
                continue;
            }
            Heart heart = new Heart(UUID.fromString(key), new Location(world, s.getInt("x"), s.getInt("y"), s.getInt("z")), s.getInt("level", 1));
            heart.treasury = s.getDouble("treasury");
            heart.shieldUntil = s.getLong("shield-until");
            heart.interestAt = s.getLong("interest-at", System.currentTimeMillis());
            heart.claimBonusApplied = s.getInt("claim-bonus");
            heart.noHostileMobs = s.getBoolean("no-hostile-mobs", true);
            put(heart);
        }
    }

    public @Nullable Heart of(UUID owner) {
        return byOwner.get(owner);
    }

    public @Nullable Heart at(Block block) {
        return byBlock.get(block);
    }

    public Collection<Heart> all() {
        return byOwner.values();
    }

    public Heart create(UUID owner, Location location, int level) {
        Heart heart = new Heart(owner, location.toBlockLocation(), level);
        put(heart);
        save();
        return heart;
    }

    public void remove(Heart heart) {
        byOwner.remove(heart.owner);
        byBlock.remove(heart.block());
        save();
    }

    private void put(Heart heart) {
        byOwner.put(heart.owner, heart);
        byBlock.put(heart.block(), heart);
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Heart heart : byOwner.values()) {
            ConfigurationSection s = yaml.createSection(heart.owner.toString());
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
        }
        try {
            yaml.save(file);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not save hearts.yml", exception);
        }
    }
}
