package io.github.andrew_pavlov_ua.fortfall.raid;

import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** Per-block data kept in the chunk's PDC (saved with the world, no database). Key: kind_x_y_z. */
public final class BlockStore {
    private final Plugin plugin;
    private final String namespace;

    public BlockStore(Plugin plugin) {
        this.plugin = plugin;
        this.namespace = new NamespacedKey(plugin, "x").getNamespace();
    }

    public @Nullable String get(String kind, Block block) {
        return block.getChunk().getPersistentDataContainer().get(key(kind, block), PersistentDataType.STRING);
    }

    public void set(String kind, Block block, String value) {
        block.getChunk().getPersistentDataContainer().set(key(kind, block), PersistentDataType.STRING, value);
    }

    public void remove(String kind, Block block) {
        block.getChunk().getPersistentDataContainer().remove(key(kind, block));
    }

    /** Every stored block of this kind within radius of center. */
    public Map<Block, String> near(String kind, Location center, int radius) {
        Map<Block, String> found = new HashMap<>();
        World world = center.getWorld();
        for (int cx = (center.getBlockX() - radius) >> 4; cx <= (center.getBlockX() + radius) >> 4; cx++) {
            for (int cz = (center.getBlockZ() - radius) >> 4; cz <= (center.getBlockZ() + radius) >> 4; cz++) {
                if (world.isChunkLoaded(cx, cz)) {
                    in(kind, world.getChunkAt(cx, cz)).forEach((block, value) -> {
                        if (block.getLocation().distanceSquared(center) <= (double) radius * radius) {
                            found.put(block, value);
                        }
                    });
                }
            }
        }
        return found;
    }

    /** Every stored block of this kind in a chunk. */
    public Map<Block, String> in(String kind, Chunk chunk) {
        Map<Block, String> found = new HashMap<>();
        String prefix = kind + "_";
        for (NamespacedKey key : chunk.getPersistentDataContainer().getKeys()) {
            if (key.getNamespace().equals(namespace) && key.getKey().startsWith(prefix)) {
                int[] xyz = coords(key.getKey());
                found.put(chunk.getWorld().getBlockAt(xyz[0], xyz[1], xyz[2]), chunk.getPersistentDataContainer().get(key, PersistentDataType.STRING));
            }
        }
        return found;
    }

    private NamespacedKey key(String kind, Block block) {
        return new NamespacedKey(plugin, keyName(kind, block.getX(), block.getY(), block.getZ()));
    }

    static String keyName(String kind, int x, int y, int z) {
        return kind + "_" + x + "_" + y + "_" + z;
    }

    /** Inverse of keyName; kind may itself contain underscores, so read from the end. */
    static int[] coords(String keyName) {
        String[] parts = keyName.split("_");
        int n = parts.length;
        return new int[]{Integer.parseInt(parts[n - 3]), Integer.parseInt(parts[n - 2]), Integer.parseInt(parts[n - 1])};
    }
}
