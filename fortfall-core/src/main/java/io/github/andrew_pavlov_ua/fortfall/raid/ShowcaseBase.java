package io.github.andrew_pavlov_ua.fortfall.raid;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.heart.FortressHearts;
import io.github.andrew_pavlov_ua.fortfall.heart.HeartRules;
import io.github.andrew_pavlov_ua.fortfall.items.CustomItem;
import me.ryanhamshire.GriefPrevention.CreateClaimResult;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.Sign;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Lantern;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;

/**
 * /fortfall showcase: a sealed underground fortress under the admin, owned by them, showing every defence the server
 * has. Two tier V Reinforced Obsidian shells with water between them, a level V Fortress Heart in its own vault,
 * Claim Alarms, a decoy Heart nearer the surface, storage, a workshop and signs that explain each piece.
 * No entrance on purpose: /sethome inside. Coordinates are relative to the base's centre column.
 */
public final class ShowcaseBase {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    public static final int COVER = 10;  // blocks of ground left above the outer shell
    static final int OUTER = 9;   // half-width of the outer shell
    static final int HEIGHT = 12; // outer shell floor to roof

    private ShowcaseBase() {}

    public static String build(FortfallPlugin plugin, Player owner) {
        World world = owner.getWorld();
        if (world.getEnvironment() != World.Environment.NORMAL || world.equals(plugin.citadel().world())) {
            return "<red>Stand in the survival overworld, where the base should go.";
        }
        int cx = owner.getLocation().getBlockX(), cz = owner.getLocation().getBlockZ();
        int ground = owner.getLocation().getBlockY() - 1;
        int roof = ground - COVER, bottom = roof - HEIGHT;
        if (bottom - 4 < world.getMinHeight()) {
            return "<red>Too close to the bottom of the world here.";
        }
        int margin = OUTER + 2;
        CreateClaimResult result = GriefPrevention.instance.dataStore.createClaim(world, cx - margin, cx + margin, bottom - 2, ground,
                cz - margin, cz + margin, owner.getUniqueId(), null, null, owner);
        if (!result.succeeded || result.claim == null) {
            return "<red>Could not claim the area (it overlaps a claim). Move somewhere unclaimed.";
        }

        BlockStore store = new BlockStore(plugin);
        String wall = new Reinforced(owner.getUniqueId(), 5, 0).encode();
        // Shells from the outside in: obsidian V, water, obsidian V, then the rooms.
        for (int dx = -OUTER; dx <= OUTER; dx++) {
            for (int dz = -OUTER; dz <= OUTER; dz++) {
                for (int y = bottom; y <= roof; y++) {
                    int ring = Math.max(Math.abs(dx), Math.abs(dz));
                    int layer = Math.min(OUTER - ring, Math.min(y - bottom, roof - y)); // 0 = outermost
                    Block block = world.getBlockAt(cx + dx, y, cz + dz);
                    if (layer == 0 || layer == 2) {
                        block.setType(Material.OBSIDIAN, false);
                        store.set(CustomItem.REINFORCED_OBSIDIAN.id(), block, wall);
                    } else if (layer == 1) {
                        block.setType(Material.WATER, false);
                    } else {
                        block.setType(Material.AIR, false);
                    }
                }
            }
        }
        int floor = bottom + 3; // first air layer inside

        // Heart vault: a tier V cube in the middle with the Heart inside.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int y = floor; y <= floor + 2; y++) {
                    if (dx != 0 || dz != 0 || y != floor + 1) {
                        Block block = world.getBlockAt(cx + dx, y, cz + dz);
                        block.setType(Material.OBSIDIAN, false);
                        store.set(CustomItem.REINFORCED_OBSIDIAN.id(), block, wall);
                    }
                }
            }
        }
        FortressHearts hearts = plugin.hearts();
        Block heartBlock = world.getBlockAt(cx, floor + 1, cz); // the claim is new, so it has no Heart yet
        heartBlock.setType(Material.LODESTONE, false);
        hearts.place(owner.getUniqueId(), heartBlock.getLocation(), 5);

        // Claim Alarms in the corners, lanterns overhead.
        for (int sx : new int[]{-5, 5}) {
            for (int sz : new int[]{-5, 5}) {
                Block bell = world.getBlockAt(cx + sx, floor, cz + sz);
                bell.setType(Material.BELL, false);
                store.set(CustomItem.CLAIM_ALARM.id(), bell, owner.getUniqueId().toString());
            }
        }
        for (int lx = -4; lx <= 4; lx += 4) {
            for (int lz = -4; lz <= 4; lz += 4) {
                if (lx != 0 || lz != 0) {
                    Block lantern = world.getBlockAt(cx + lx, floor + 6, cz + lz);
                    lantern.setType(Material.LANTERN, false);
                    if (lantern.getBlockData() instanceof Lantern hanging) {
                        hanging.setHanging(true);
                        lantern.setBlockData(hanging, false);
                    }
                }
            }
        }

        // Storage on the west side, workshop on the east side.
        for (int dz = -4; dz <= 4; dz += 2) {
            facing(world.getBlockAt(cx - 6, floor, cz + dz), Material.CHEST, BlockFace.EAST);
        }
        facing(world.getBlockAt(cx - 6, floor, cz + 6), Material.ENDER_CHEST, BlockFace.EAST);
        world.getBlockAt(cx + 6, floor, cz - 4).setType(Material.CRAFTING_TABLE, false);
        facing(world.getBlockAt(cx + 6, floor, cz - 2), Material.ANVIL, BlockFace.NORTH);
        world.getBlockAt(cx + 6, floor, cz).setType(Material.ENCHANTING_TABLE, false);
        world.getBlockAt(cx + 6, floor, cz + 2).setType(Material.SMITHING_TABLE, false);
        facing(world.getBlockAt(cx + 6, floor, cz + 4), Material.FURNACE, BlockFace.WEST);

        // Star Shard Spawner corner: a chest with one to place, next to its sign.
        Block kit = world.getBlockAt(cx, floor, cz + 6);
        facing(kit, Material.CHEST, BlockFace.NORTH);
        if (kit.getState() instanceof Chest chest) {
            chest.getBlockInventory().addItem(plugin.items().create(CustomItem.STAR_SPAWNER, 1), plugin.items().create(CustomItem.SIEGE_PICKAXE, 1, 5));
        }

        // Decoy: a plain lodestone in plain obsidian, halfway up. Raiders who dig for the Heart find this first.
        int decoy = roof + COVER / 2;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int y = decoy - 1; y <= decoy + 1; y++) {
                    world.getBlockAt(cx + dx, y, cz + dz).setType(dx == 0 && dz == 0 && y == decoy ? Material.LODESTONE : Material.OBSIDIAN, false);
                }
            }
        }

        HeartRules rules = hearts.rules();
        int hits = plugin.getConfig().getIntegerList("reinforced-obsidian.tier-hits").stream().reduce((a, b) -> b).orElse(14);
        int alarm = plugin.getConfig().getInt("claim-alarm.radius", 24) + plugin.getConfig().getInt("claim-alarm.radius-per-heart-level", 8) * 5;
        // Signs (15 characters a line fit) on the north wall, the vault and by the Star Shard Spawner chest.
        sign(world.getBlockAt(cx - 4, floor + 2, cz - 6), BlockFace.SOUTH, "<dark_purple>Tier V walls", "2 shells x " + hits, "Breach Charges", "(Heart level V)");
        sign(world.getBlockAt(cx - 1, floor + 2, cz - 6), BlockFace.SOUTH, "<blue>Water layer", "between shells:", "plain TNT can't", "break blocks");
        sign(world.getBlockAt(cx + 2, floor + 2, cz - 6), BlockFace.SOUTH, "<gold>Claim Alarms", "ring for bombs", "in " + alarm + " blocks");
        sign(world.getBlockAt(cx + 5, floor + 2, cz - 6), BlockFace.SOUTH, "<red>No entrance", "/sethome inside", "Hit walls lock", "for 10 minutes");
        sign(world.getBlockAt(cx, floor + 1, cz - 2), BlockFace.NORTH, "<gold>Heart level V", "in its own vault", "Crack: " + rules.crackSeconds(5, true) + "s", rules.crackSeconds(5, false) + "s offline");
        sign(world.getBlockAt(cx - 2, floor + 2, cz + 6), BlockFace.NORTH, "<light_purple>Shard Spawner", "in the chest:", "place it here,", "finds Shards");
        sign(world.getBlockAt(cx + 2, floor + 2, cz + 6), BlockFace.NORTH, "<gray>Decoy Heart", "plain lodestone", COVER / 2 + " blocks up", "wastes charges");

        owner.teleport(world.getBlockAt(cx + 3, floor, cz + 3).getLocation().add(0.5, 0, 0.5));
        return "<green>Showcase base built under " + cx + " " + cz + " (claim #" + result.claim.getID() + "): tier V double walls with water between, "
                + "a level V Fortress Heart in its vault, 4 Claim Alarms, a decoy Heart above. You're inside: <yellow>/sethome showcase</yellow> to come back.";
    }

    private static void facing(Block block, Material type, BlockFace face) {
        block.setType(type, false);
        if (block.getBlockData() instanceof Directional directional) {
            directional.setFacing(face);
            block.setBlockData(directional, false);
        }
    }

    private static void sign(Block block, BlockFace face, String... lines) {
        facing(block, Material.DARK_OAK_WALL_SIGN, face);
        if (block.getState() instanceof Sign sign) {
            for (int i = 0; i < lines.length; i++) {
                sign.getSide(Side.FRONT).line(i, MM.deserialize(lines[i]));
            }
            sign.setWaxed(true);
            sign.update(true, false);
        }
    }
}
