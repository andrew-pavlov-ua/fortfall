package io.github.andrew_pavlov_ua.fortfall.spawn;

import org.bukkit.Axis;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Banner;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.Orientable;
import org.bukkit.block.data.type.Candle;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.data.type.Lantern;
import org.bukkit.block.data.type.Light;
import org.bukkit.block.data.type.Slab;
import org.bukkit.block.data.type.Stairs;

import java.util.List;
import java.util.Random;

/**
 * Builds the FORTFALL capital on a floating island in the spawn world: a 46-high keep with the RTP portal in its hall,
 * a plaza with kiosk shrines and a lava ring, an inner wall, a walled city of houses, an outer wall with eight towers,
 * and a few small floating islets around it. Pure block placement around (0, floorY, 0): entities are added by
 * {@link Citadel}. Seeded, so every rebuild looks the same.
 */
final class CitadelBuilder {
    static final int KEEP = 15;          // keep walls at |x| or |z| = 14..15
    static final int KEEP_TOP = 54;
    static final int INNER = 44;         // inner wall radius, 3 thick
    static final int INNER_TOP = 20;
    static final int OUTER = 100;        // outer wall radius, 3 thick
    static final int OUTER_TOP = 16;
    static final int ISLAND = 118;
    static final int CLEAR = 170;        // the build (islets included) fits in this square
    static final int DEPTH = 85;         // island underside reaches this far down
    static final int HEIGHT = 105;       // the keep's beacon, above the floor
    static final int SPAWN_DZ = 33;      // players appear on the south avenue, inside the lava ring, facing the keep
    static final int AVENUE = 3;         // avenues are 7 wide along both axes
    private static final List<BlockFace> SIDES = List.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST);

    private final World world;
    private final int fy;
    private final Random random = new Random(1337);

    CitadelBuilder(World world, int floorY) {
        this.world = world;
        this.fy = floorY;
    }

    void build() {
        clear();
        island();
        islets();
        plaza();
        lavaRing();
        gardens();
        keep();
        portal();
        caseVaults();
        throneRoom();
        balcony();
        imperialBanners();
        ringWall(INNER, INNER_TOP, 8);
        for (int k = 0; k < 4; k++) {
            double a = Math.toRadians(45 + 90 * k);
            tower((int) Math.round((INNER + 1.5) * Math.sin(a)), (int) Math.round(-(INNER + 1.5) * Math.cos(a)), 5, INNER_TOP + 12);
        }
        ringWall(OUTER, OUTER_TOP, 9);
        for (int k = 0; k < 8; k++) {
            double a = Math.toRadians(22.5 + 45 * k);
            tower((int) Math.round((OUTER + 1.5) * Math.sin(a)), (int) Math.round(-(OUTER + 1.5) * Math.cos(a)), 5, OUTER_TOP + 12);
        }
        for (BlockFace face : SIDES) {
            gatehouse(face, INNER, INNER_TOP + 6);
            gatehouse(face, OUTER, OUTER_TOP + 8);
        }
        city();
        for (Kiosk kiosk : Kiosk.ALL) {
            shrine(kiosk);
        }
        lampPosts();
        meadowDetails();
        airship();
        lights();
    }

    /** Empties the whole box, so a rebuild after a design change leaves nothing behind. */
    private void clear() {
        for (int dx = -CLEAR; dx <= CLEAR; dx++) {
            for (int dz = -CLEAR; dz <= CLEAR; dz++) {
                for (int y = fy - DEPTH - 15; y <= fy + HEIGHT; y++) {
                    Block block = block(dx, y, dz);
                    if (!block.isEmpty()) {
                        block.setType(Material.AIR, false);
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- island

    /** A rock island: flat top, ragged edge, tapering underside of stone, deepslate and glowing blackstone. */
    private void island() {
        for (int dx = -ISLAND - 6; dx <= ISLAND + 6; dx++) {
            for (int dz = -ISLAND - 6; dz <= ISLAND + 6; dz++) {
                double edge = ISLAND + 3 * noise(dx, dz, 0.09);
                double r = r(dx, dz);
                if (r > edge) {
                    continue;
                }
                double t = r / edge;
                int depth = (int) (5 + (DEPTH - 12) * Math.pow(1 - t * t, 1.4) + 4 * noise(dz, dx, 0.17));
                for (int d = 1; d <= depth; d++) {
                    double f = (double) d / depth;
                    Material m;
                    if (d <= 3 && r > OUTER + 3) {
                        m = Material.DIRT;
                    } else if (f < 0.35) {
                        m = pick(Material.STONE, 0.3, random.nextBoolean() ? Material.ANDESITE : Material.TUFF);
                    } else if (f < 0.75) {
                        m = pick(Material.DEEPSLATE, 0.25, Material.COBBLED_DEEPSLATE);
                    } else {
                        m = pick(Material.BLACKSTONE, 0.3, random.nextDouble() < 0.3 ? Material.MAGMA_BLOCK : Material.BASALT);
                    }
                    set(dx, fy - d, dz, m);
                }
                // Hanging basalt spikes under the island.
                if (random.nextDouble() < 0.003 && t < 0.8) {
                    int len = 4 + random.nextInt(12);
                    for (int s = 1; s <= len; s++) {
                        set(dx, fy - depth - s, dz, Material.BASALT);
                        if (s < len / 2) { // thick at the root
                            for (BlockFace side : SIDES) {
                                set(dx + side.getModX(), fy - depth - s, dz + side.getModZ(), Material.BLACKSTONE);
                            }
                        }
                    }
                    set(dx, fy - depth - len, dz, Bukkit.createBlockData("minecraft:pointed_dripstone[vertical_direction=down,thickness=tip]"));
                }
                // Glow berry vines hang from the outer underside and light it up from below.
                if (t > 0.7 && random.nextDouble() < 0.05) {
                    int len = 2 + random.nextInt(6);
                    for (int s = 1; s <= len; s++) {
                        set(dx, fy - depth - s, dz, Bukkit.createBlockData(s == len ? "minecraft:cave_vines[berries=true,age=25]" : "minecraft:cave_vines_plant[berries=" + (random.nextDouble() < 0.4) + "]"));
                    }
                }
                if (r > OUTER + 3) {
                    meadow(dx, dz);
                } else {
                    set(dx, fy, dz, pick(Material.COBBLED_DEEPSLATE, 0.4, random.nextBoolean() ? Material.DEEPSLATE_TILES : Material.POLISHED_DEEPSLATE));
                }
            }
        }
    }

    private void meadow(int dx, int dz) {
        set(dx, fy, dz, pick(Material.GRASS_BLOCK, 0.2, random.nextBoolean() ? Material.MOSS_BLOCK : Material.COARSE_DIRT));
        double roll = random.nextDouble();
        if (roll < 0.12) {
            set(dx, fy + 1, dz, Material.SHORT_GRASS);
        } else if (roll < 0.14) {
            set(dx, fy + 1, dz, random.nextBoolean() ? Material.RED_TULIP : Material.POPPY);
        } else if (roll < 0.15) {
            set(dx, fy + 1, dz, Material.FERN);
        }
    }

    /** Small rocks floating around the capital, each with a crimson tree. */
    private void islets() {
        for (int k = 0; k < 7; k++) {
            double a = Math.toRadians(k * 51.4 + 20);
            int dist = 138 + random.nextInt(18);
            int ix = (int) Math.round(dist * Math.sin(a));
            int iz = (int) Math.round(-dist * Math.cos(a));
            int iy = fy - 12 + random.nextInt(28);
            int size = 4 + random.nextInt(4);
            for (int dx = -size; dx <= size; dx++) {
                for (int dz = -size; dz <= size; dz++) {
                    double r = r(dx, dz) + noise(ix + dx, iz + dz, 0.4);
                    if (r > size) {
                        continue;
                    }
                    int depth = (int) (2 + (size * 1.8) * (1 - r / size));
                    for (int d = 1; d <= depth; d++) {
                        block(ix + dx, iy - d, iz + dz).setType(d < 3 ? Material.DIRT : pick(Material.STONE, 0.4, Material.DEEPSLATE), false);
                    }
                    block(ix + dx, iy, iz + dz).setType(pick(Material.GRASS_BLOCK, 0.25, Material.MOSS_BLOCK), false);
                }
            }
            tree(ix, iy, iz);
        }
    }

    // ---------------------------------------------------------------- plaza

    private void plaza() {
        for (int dx = -INNER; dx <= INNER; dx++) {
            for (int dz = -INNER; dz <= INNER; dz++) {
                double r = r(dx, dz);
                if (r >= INNER) {
                    continue;
                }
                int across = Math.min(Math.abs(dx), Math.abs(dz));
                Material m = r < 34
                        ? (angleStep(dx, dz, 24) % 2 == 0 ? pick(Material.POLISHED_BLACKSTONE_BRICKS, 0.15, Material.CRACKED_POLISHED_BLACKSTONE_BRICKS) : Material.DEEPSLATE_TILES)
                        : pick(Material.TUFF_BRICKS, 0.15, Material.POLISHED_TUFF);
                if (r >= 20.5 && r < 21.5) {
                    m = Material.RED_NETHER_BRICKS;
                }
                if (r >= 33.5 && r < 34.5) {
                    m = angleStep(dx, dz, 48) % 4 == 0 ? Material.GILDED_BLACKSTONE : Material.CHISELED_POLISHED_BLACKSTONE;
                }
                if (across <= AVENUE) {
                    m = across == AVENUE ? Material.DEEPSLATE_TILES : Material.POLISHED_DEEPSLATE;
                }
                set(dx, fy, dz, m);
            }
        }
    }

    /** Lava under glass between the plaza and the inner wall: glows, can't hurt anyone. The island holds it in. */
    private void lavaRing() {
        for (int dx = -41; dx <= 41; dx++) {
            for (int dz = -41; dz <= 41; dz++) {
                double r = r(dx, dz);
                if (r >= 38 && r < 40.5) {
                    set(dx, fy - 1, dz, Material.LAVA);
                    set(dx, fy, dz, Math.min(Math.abs(dx), Math.abs(dz)) <= AVENUE ? Material.TINTED_GLASS : Material.ORANGE_STAINED_GLASS);
                }
            }
        }
    }

    /** Crimson trees between the kiosks and the lava, two per quarter. */
    private void gardens() {
        for (int quadrant = 0; quadrant < 4; quadrant++) {
            for (int off : new int[]{-15, 15}) {
                double a = Math.toRadians(45 + quadrant * 90 + off);
                int tx = (int) Math.round(34.5 * Math.sin(a));
                int tz = (int) Math.round(-34.5 * Math.cos(a));
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (dx * dx + dz * dz <= 5) {
                            set(tx + dx, fy, tz + dz, Material.CRIMSON_NYLIUM);
                        }
                    }
                }
                tree(tx, fy, tz);
            }
        }
    }

    private void tree(int tx, int groundY, int tz) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if ((dx != 0 || dz != 0) && dx * dx + dz * dz <= 5 && random.nextDouble() < 0.4
                        && block(tx + dx, groundY + 1, tz + dz).isEmpty()) {
                    set(tx + dx, groundY + 1, tz + dz, random.nextBoolean() ? Material.CRIMSON_ROOTS : Material.CRIMSON_FUNGUS);
                }
            }
        }
        int top = groundY + 6 + random.nextInt(3);
        for (int y = groundY + 1; y <= top; y++) {
            set(tx, y, tz, Material.CRIMSON_STEM);
        }
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = -1; dy <= 2; dy++) {
                    double d = Math.sqrt(dx * dx + dz * dz + dy * dy * 2.2);
                    if (d > 3.2 || (dx == 0 && dz == 0 && dy <= 0)) {
                        continue;
                    }
                    set(tx + dx, top + dy, tz + dz, d < 2 && random.nextDouble() < 0.35 ? Material.SHROOMLIGHT : Material.NETHER_WART_BLOCK);
                    if (dy == -1 && d > 2 && random.nextDouble() < 0.45) {
                        int len = 1 + random.nextInt(3);
                        for (int v = 1; v <= len; v++) {
                            set(tx + dx, top - 1 - v, tz + dz, v == len ? Material.WEEPING_VINES : Material.WEEPING_VINES_PLANT);
                        }
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- keep

    /** The keep: 27x27, 46 high, pilasters, red windows, four arched entrances, round corner turrets with spires. */
    private void keep() {
        int top = fy + KEEP_TOP;
        for (int dx = -KEEP - 1; dx <= KEEP + 1; dx++) {
            for (int dz = -KEEP - 1; dz <= KEEP + 1; dz++) {
                int edge = Math.max(Math.abs(dx), Math.abs(dz));
                int along = Math.abs(dx) >= Math.abs(dz) ? dz : dx; // position along the face
                if (edge <= KEEP - 2) {
                    set(dx, fy, dz, hallFloor(dx, dz));
                    set(dx, top, dz, Material.POLISHED_DEEPSLATE); // ceiling and roof
                    continue;
                }
                if (edge == KEEP + 1) {
                    // Pilasters stand out from the wall every 5 blocks.
                    if (Math.floorMod(along, 5) == 0 && Math.abs(along) <= KEEP && Math.abs(along) > 4) {
                        for (int y = fy + 1; y <= top - 2; y++) {
                            set(dx, y, dz, Material.POLISHED_BLACKSTONE_BRICKS);
                        }
                        set(dx, top - 1, dz, Material.CHISELED_POLISHED_BLACKSTONE);
                    }
                    continue;
                }
                for (int y = fy; y <= top; y++) {
                    int h = y - fy;
                    Material m = h % 12 == 0 ? Material.POLISHED_BLACKSTONE_BRICKS
                            : pick(Material.DEEPSLATE_BRICKS, 0.15, random.nextBoolean() ? Material.CRACKED_DEEPSLATE_BRICKS : Material.DEEPSLATE_TILES);
                    int slot = Math.floorMod(along, 5);
                    boolean window = (slot == 2 || slot == 3) && Math.abs(along) > 5 && Math.abs(along) < KEEP - 1
                            && ((h >= 16 && h <= 22) || (h >= 29 && h <= 36));
                    if (window) {
                        m = Material.RED_STAINED_GLASS;
                    }
                    boolean north = dz < 0 && Math.abs(dz) > Math.abs(dx); // the throne stands there: no door behind it
                    if (arch(along, h) && !north) {
                        m = Material.AIR;
                    } else if (Math.abs(along) == 4 && h <= 12 || Math.abs(along) <= 4 && h == 12) {
                        m = h == 12 && along == 0 ? Material.GILDED_BLACKSTONE : Material.CHISELED_POLISHED_BLACKSTONE;
                    }
                    set(dx, y, dz, m);
                }
                // Parapet with merlons on the roof edge.
                if (edge == KEEP && (dx + dz) % 2 == 0) {
                    set(dx, top + 1, dz, Material.POLISHED_BLACKSTONE);
                }
            }
        }
        // Arch entrances get a floor and a paved apron; banners either side outside.
        for (BlockFace face : SIDES) {
            for (int depth = KEEP - 1; depth <= KEEP + 3; depth++) {
                for (int p = -3; p <= 3; p++) {
                    set(face.getModX() * depth + perpX(face) * p, fy, face.getModZ() * depth + perpZ(face) * p,
                            Math.abs(p) == 3 ? Material.GILDED_BLACKSTONE : Material.POLISHED_DEEPSLATE);
                }
            }
            for (int p : new int[]{-5, 5}) {
                banner(face.getModX() * (KEEP + 2) + perpX(face) * p, fy + 9, face.getModZ() * (KEEP + 2) + perpZ(face) * p, face, true);
            }
            if (face == BlockFace.NORTH) {
                continue; // no arch on the throne side
            }
            set(face.getModX() * KEEP, fy + 9, face.getModZ() * KEEP, Bukkit.createBlockData(Material.LANTERN, d -> ((Lantern) d).setHanging(true)));
        }
        for (int[] c : new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
            turret(c[0] * KEEP, c[1] * KEEP, top);
        }
        crown(top);
        // Chandeliers and wall banners in the hall.
        for (int[] c : new int[][]{{6, 6}, {6, -6}, {-6, 6}, {-6, -6}}) {
            for (int y = top - 1; y >= top - 18; y--) {
                set(c[0], y, c[1], Material.IRON_CHAIN);
            }
            set(c[0], top - 19, c[1], Bukkit.createBlockData(Material.SOUL_LANTERN, d -> ((Lantern) d).setHanging(true)));
        }
        for (BlockFace face : SIDES) {
            for (int p : new int[]{-8, 8}) {
                banner(face.getModX() * (KEEP - 2) + perpX(face) * p, fy + 14, face.getModZ() * (KEEP - 2) + perpZ(face) * p, face.getOppositeFace(), true);
            }
        }
    }

    /** A second, narrower tier on the roof with a great spire, capped in gold under a red beacon seen from the whole island. */
    private void crown(int roof) {
        int top = roof + 16;
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                int edge = Math.max(Math.abs(dx), Math.abs(dz));
                int along = Math.abs(dx) >= Math.abs(dz) ? dz : dx;
                if (edge < 6) {
                    continue;
                }
                for (int y = roof + 1; y <= top; y++) {
                    int h = y - roof;
                    boolean window = Math.abs(along) <= 1 && h >= 5 && h <= 11;
                    set(dx, y, dz, window ? Material.RED_STAINED_GLASS : h % 8 == 0 ? Material.POLISHED_BLACKSTONE_BRICKS
                            : pick(Material.DEEPSLATE_BRICKS, 0.15, Material.CRACKED_DEEPSLATE_BRICKS));
                }
                if (edge == 7 && (dx + dz) % 2 == 0) {
                    set(dx, top + 1, dz, Material.POLISHED_BLACKSTONE);
                }
            }
        }
        spire(0, top + 1, 0, 6, 19);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                set(dx, top + 19, dz, Material.GOLD_BLOCK);
            }
        }
        set(0, top + 20, 0, Material.BEACON);
        set(0, top + 21, 0, Material.RED_STAINED_GLASS);
    }

    /** True where an entrance arch is open: 7 wide, 9 high with a rounded top. */
    private static boolean arch(int along, int h) {
        int a = Math.abs(along);
        return h >= 1 && (h <= 9 && a <= 3 || h == 10 && a <= 2 || h == 11 && a <= 1);
    }

    private static Material hallFloor(int dx, int dz) {
        double r = r(dx, dz);
        if (Math.min(Math.abs(dx), Math.abs(dz)) <= 1) {
            return Material.RED_NETHER_BRICKS;
        }
        if (r >= 8.5 && r < 9.5) {
            return Material.GILDED_BLACKSTONE;
        }
        return (Math.abs(dx) + Math.abs(dz)) % 2 == 0 ? Material.POLISHED_BLACKSTONE_BRICKS : Material.POLISHED_DEEPSLATE;
    }

    private void turret(int tx, int tz, int keepTop) {
        int top = keepTop + 8;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                double r = r(dx, dz);
                if (r > 3.6) {
                    continue;
                }
                for (int y = fy; y <= top; y++) {
                    set(tx + dx, y, tz + dz, (y - fy) % 6 == 0 ? Material.POLISHED_BLACKSTONE_BRICKS : Material.DEEPSLATE_TILES);
                }
                if (r > 2.6 && (dx == 0 || dz == 0)) {
                    for (int y = fy + 20; y <= top - 3; y += 8) {
                        set(tx + dx, y, tz + dz, Material.BLACK_STAINED_GLASS);
                        set(tx + dx, y + 1, tz + dz, Material.BLACK_STAINED_GLASS);
                    }
                }
            }
        }
        spire(tx, top + 1, tz, 4, 14);
    }

    /** A cone roof with a red band at its foot and a lightning rod on the tip. */
    private void spire(int tx, int baseY, int tz, int radius, int height) {
        for (int h = 0; h < height; h++) {
            double rr = radius + 0.6 - (radius + 0.6) * h / height;
            for (int dx = -radius - 1; dx <= radius + 1; dx++) {
                for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                    if (r(dx, dz) <= rr) {
                        set(tx + dx, baseY + h, tz + dz, h == 0 ? Material.RED_NETHER_BRICKS : Material.DEEPSLATE_TILES);
                    }
                }
            }
        }
        set(tx, baseY + height, tz, Material.LIGHTNING_ROD);
    }

    /** The RTP portal stands in the middle of the hall, facing the south entrance. Walking in starts /rtp (Citadel). */
    private void portal() {
        for (int dx = -5; dx <= 5; dx++) {
            for (int y = fy + 1; y <= fy + 12; y++) {
                int a = Math.abs(dx);
                if (a == 5 || y == fy + 12) {
                    set(dx, y, 0, (a + y) % 2 == 0 ? Material.GILDED_BLACKSTONE : Material.POLISHED_BLACKSTONE_BRICKS);
                } else if (a == 4 || y == fy + 1 || y == fy + 11) {
                    set(dx, y, 0, a == 4 && (y == fy + 1 || y == fy + 11) ? Material.CRYING_OBSIDIAN : Material.OBSIDIAN);
                } else {
                    set(dx, y, 0, Bukkit.createBlockData(Material.NETHER_PORTAL, d -> ((Orientable) d).setAxis(Axis.X)));
                }
            }
        }
        // Steps up to it from both sides, and soul-fire pillars around.
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz : new int[]{-1, 1}) {
                set(dx, fy + 1, dz, Bukkit.createBlockData(Material.POLISHED_BLACKSTONE_STAIRS, d -> {
                    ((Stairs) d).setFacing(dz < 0 ? BlockFace.SOUTH : BlockFace.NORTH);
                    ((Bisected) d).setHalf(Bisected.Half.BOTTOM);
                }));
            }
        }
        for (int[] p : new int[][]{{8, 5}, {8, -5}, {-8, 5}, {-8, -5}}) {
            for (int y = fy + 1; y <= fy + 7; y++) {
                set(p[0], y, p[1], y == fy + 7 ? Material.CRYING_OBSIDIAN : Material.OBSIDIAN);
            }
            set(p[0], fy + 8, p[1], Material.SOUL_CAMPFIRE);
        }
    }

    // ---------------------------------------------------------------- walls

    /** A round wall, 3 thick, with merlons and lanterns, and gates on the four avenues. */
    private void ringWall(int radius, int height, int gateHeight) {
        for (int dx = -radius - 3; dx <= radius + 3; dx++) {
            for (int dz = -radius - 3; dz <= radius + 3; dz++) {
                double r = r(dx, dz);
                if (r < radius || r >= radius + 3) {
                    continue;
                }
                boolean gate = Math.min(Math.abs(dx), Math.abs(dz)) <= AVENUE;
                for (int y = fy; y <= fy + height; y++) {
                    int h = y - fy;
                    if (gate && h >= 1 && (h <= gateHeight - 1 || h == gateHeight && Math.min(Math.abs(dx), Math.abs(dz)) <= 2)) {
                        // A raised portcullis: its teeth show in the top of the arch, in the middle of the wall.
                        boolean teeth = h >= gateHeight - 1 && r >= radius + 1 && r < radius + 2;
                        set(dx, y, dz, teeth ? Material.IRON_BARS : Material.AIR);
                        continue;
                    }
                    Material m = h == height ? Material.POLISHED_BLACKSTONE_BRICKS
                            : pick(Material.DEEPSLATE_BRICKS, 0.18, random.nextBoolean() ? Material.CRACKED_DEEPSLATE_BRICKS : Material.DEEPSLATE_TILES);
                    set(dx, y, dz, gate && h == 0 ? Material.POLISHED_DEEPSLATE : m);
                }
                if (r >= radius + 2) {
                    int step = angleStep(dx, dz, radius * 6);
                    if (step % 2 == 0) {
                        set(dx, fy + height + 1, dz, Material.POLISHED_BLACKSTONE);
                        if (step % 16 == 0) {
                            set(dx, fy + height + 2, dz, Material.LANTERN);
                        }
                    }
                }
            }
        }
    }

    /** Two square towers flanking a gate, with banners on both faces and a lantern in the arch. */
    private void gatehouse(BlockFace face, int radius, int top) {
        for (int side : new int[]{-1, 1}) {
            for (int depth = radius - 2; depth <= radius + 4; depth++) {
                for (int p = 5; p <= 8; p++) {
                    int dx = face.getModX() * depth + perpX(face) * p * side;
                    int dz = face.getModZ() * depth + perpZ(face) * p * side;
                    boolean shell = depth == radius - 2 || depth == radius + 4 || p == 5 || p == 8;
                    for (int y = fy; y <= fy + top; y++) {
                        set(dx, y, dz, (y - fy) % 6 == 0 || shell && (p == 5 || p == 8) && (depth == radius - 2 || depth == radius + 4)
                                ? Material.POLISHED_BLACKSTONE_BRICKS : Material.DEEPSLATE_BRICKS);
                    }
                    if (shell && (depth + p) % 2 == 0) {
                        set(dx, fy + top + 1, dz, Material.POLISHED_BLACKSTONE);
                    }
                }
            }
            int bp = 6 * side;
            banner(face.getModX() * (radius + 5) + perpX(face) * bp, fy + top - 4, face.getModZ() * (radius + 5) + perpZ(face) * bp, face, false);
            banner(face.getModX() * (radius - 3) + perpX(face) * bp, fy + top - 4, face.getModZ() * (radius - 3) + perpZ(face) * bp, face.getOppositeFace(), false);
            set(face.getModX() * radius + perpX(face) * 6 * side, fy + top + 2, face.getModZ() * radius + perpZ(face) * 6 * side, Material.CAMPFIRE);
        }
        // The road runs through the gate.
        for (int depth = radius - 2; depth <= radius + 4; depth++) {
            for (int p = -4; p <= 4; p++) {
                int dx = face.getModX() * depth + perpX(face) * p;
                int dz = face.getModZ() * depth + perpZ(face) * p;
                set(dx, fy, dz, Math.abs(p) == 4 ? Material.DEEPSLATE_TILES : Material.POLISHED_DEEPSLATE);
            }
        }
        set(face.getModX() * (radius + 1), fy + 7, face.getModZ() * (radius + 1), Bukkit.createBlockData(Material.LANTERN, d -> ((Lantern) d).setHanging(true)));
    }

    /** A round tower with arrow slits, a ring of banners and a cone roof. */
    private void tower(int tx, int tz, int radius, int height) {
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                double r = r(dx, dz);
                if (r > radius + 0.5) {
                    continue;
                }
                for (int y = fy; y <= fy + height; y++) {
                    int h = y - fy;
                    set(tx + dx, y, tz + dz, h % 6 == 0 ? Material.POLISHED_BLACKSTONE_BRICKS
                            : pick(Material.DEEPSLATE_TILES, 0.12, Material.CRACKED_DEEPSLATE_TILES));
                }
                if (r > radius - 0.5) {
                    if ((angleStep(dx, dz, 20) & 1) == 0) {
                        set(tx + dx, fy + height + 1, tz + dz, Material.POLISHED_BLACKSTONE);
                    }
                    if (dx == 0 || dz == 0) {
                        for (int y = fy + 8; y <= fy + height - 4; y += 7) {
                            set(tx + dx, y, tz + dz, Material.BLACK_STAINED_GLASS);
                            set(tx + dx, y + 1, tz + dz, Material.BLACK_STAINED_GLASS);
                        }
                    }
                }
            }
        }
        spire(tx, fy + height + 2, tz, radius - 1, 10);
        for (BlockFace face : SIDES) {
            banner(tx + face.getModX() * (radius + 1), fy + height - 3, tz + face.getModZ() * (radius + 1), face, false);
        }
    }

    // ---------------------------------------------------------------- city

    /** The city ring between the walls: roads, then houses on a grid, each facing the centre. */
    private void city() {
        for (int dx = -OUTER; dx <= OUTER; dx++) {
            for (int dz = -OUTER; dz <= OUTER; dz++) {
                double r = r(dx, dz);
                if (r < INNER + 3 || r >= OUTER) {
                    continue;
                }
                int across = Math.min(Math.abs(dx), Math.abs(dz));
                boolean ring = r < INNER + 7 || r >= OUTER - 4 || (r >= 62 && r < 65) || (r >= 76 && r < 80);
                if (across <= AVENUE || ring) {
                    set(dx, fy, dz, across == AVENUE && !ring ? Material.DEEPSLATE_TILES
                            : pick(Material.POLISHED_BLACKSTONE_BRICKS, 0.2, Material.CRACKED_POLISHED_BLACKSTONE_BRICKS));
                } else if (r >= 80) {
                    set(dx, fy, dz, pick(Material.GRASS_BLOCK, 0.15, random.nextBoolean() ? Material.MOSS_BLOCK : Material.PODZOL)); // the garden district
                }
            }
        }
        // Two rings of houses between the ring roads; none on the avenues.
        for (double ringR : new double[]{56.5, 70.5}) {
            int n = (int) (2 * Math.PI * ringR / 13);
            for (int i = 0; i < n; i++) {
                double deg = (i + 0.5) * 360.0 / n;
                double a = Math.toRadians(deg);
                int hx = (int) Math.round(ringR * Math.sin(a));
                int hz = (int) Math.round(-ringR * Math.cos(a));
                if (Math.min(Math.abs(hx), Math.abs(hz)) >= 9) {
                    house(hx, hz);
                }
            }
        }
        district();
        // Avenue continues past the outer gates to an overlook at the island's edge.
        for (BlockFace face : SIDES) {
            for (int depth = OUTER + 5; depth <= ISLAND - 4; depth++) {
                for (int p = -AVENUE; p <= AVENUE; p++) {
                    int dx = face.getModX() * depth + perpX(face) * p;
                    int dz = face.getModZ() * depth + perpZ(face) * p;
                    set(dx, fy, dz, Math.abs(p) == AVENUE ? Material.DEEPSLATE_TILES : Material.POLISHED_DEEPSLATE);
                    set(dx, fy + 1, dz, Material.AIR);
                    if (depth == ISLAND - 4 || Math.abs(p) == AVENUE && depth > ISLAND - 8) {
                        set(dx, fy + 1, dz, Material.POLISHED_BLACKSTONE_WALL);
                    }
                }
            }
        }
    }

    /**
     * The outer district between the last ring road and the outer wall: in each quarter a fountain square, market
     * stalls under striped awnings, green trees, and giant knight statues guarding the outer gates.
     */
    private void district() {
        for (int q = 0; q < 4; q++) {
            double base = 45 + 90 * q;
            fountain(polar(88, base)[0], polar(88, base)[1]);
            for (int off : new int[]{-30, -16, 16, 30}) {
                int[] at = polar(87, base + off);
                if (Math.min(Math.abs(at[0]), Math.abs(at[1])) >= 10) {
                    stall(at[0], at[1], random.nextInt(4));
                }
            }
            for (int off : new int[]{-38, -23, -8, 8, 23, 38}) {
                int[] at = polar(off % 2 == 0 ? 93 : 82, base + off);
                if (Math.min(Math.abs(at[0]), Math.abs(at[1])) >= 9) {
                    greenTree(at[0], at[1]);
                }
            }
        }
        for (BlockFace face : SIDES) {
            for (int side : new int[]{-1, 1}) {
                int depth = OUTER - 9;
                statue(face.getModX() * depth + perpX(face) * 8 * side, face.getModZ() * depth + perpZ(face) * 8 * side,
                        side < 0 ? (perpX(face) != 0 ? BlockFace.EAST : BlockFace.SOUTH) : (perpX(face) != 0 ? BlockFace.WEST : BlockFace.NORTH));
            }
        }
    }

    private static int[] polar(double radius, double degrees) {
        double a = Math.toRadians(degrees);
        return new int[]{(int) Math.round(radius * Math.sin(a)), (int) Math.round(-radius * Math.cos(a))};
    }

    /** A round basin of still water with a lantern column in the middle. */
    private void fountain(int fx, int fz) {
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                double r = r(dx, dz);
                if (r < 7.5) {
                    set(fx + dx, fy, fz + dz, r >= 6.5 ? Material.CHISELED_POLISHED_BLACKSTONE : Material.POLISHED_DEEPSLATE);
                }
                if (r >= 4.5 && r < 5.5) {
                    set(fx + dx, fy + 1, fz + dz, Material.POLISHED_BLACKSTONE_BRICKS);
                } else if (r < 4.5) {
                    set(fx + dx, fy - 1, fz + dz, Material.POLISHED_BLACKSTONE);
                    set(fx + dx, fy, fz + dz, Material.WATER);
                    if (r > 2 && random.nextDouble() < 0.12) {
                        set(fx + dx, fy + 1, fz + dz, Material.LILY_PAD);
                    }
                }
            }
        }
        for (int y = fy; y <= fy + 4; y++) {
            set(fx, y, fz, y == fy + 4 ? Material.GILDED_BLACKSTONE : Material.POLISHED_BLACKSTONE_WALL);
        }
        set(fx, fy + 5, fz, Material.SOUL_LANTERN);
        set(fx, fy + 1, fz, Material.SEA_LANTERN); // glows up through the water
    }

    /** A 3x3 market stall: posts, a counter with goods, a striped wool awning. */
    private void stall(int sx, int sz, int colour) {
        Material[][] stripes = {{Material.RED_WOOL, Material.WHITE_WOOL}, {Material.YELLOW_WOOL, Material.ORANGE_WOOL},
                {Material.GREEN_WOOL, Material.LIME_WOOL}, {Material.BLUE_WOOL, Material.LIGHT_BLUE_WOOL}};
        Material[] goods = {Material.BARREL, Material.CHEST, Material.HAY_BLOCK, Material.MELON, Material.PUMPKIN, Material.SMOKER};
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                set(sx + dx, fy, sz + dz, Material.SPRUCE_PLANKS);
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                    set(sx + dx, fy + 4, sz + dz, stripes[colour][(dx + 1) % 2]);
                }
                if (Math.abs(dx) == 1 && Math.abs(dz) == 1) {
                    for (int y = fy + 1; y <= fy + 3; y++) {
                        set(sx + dx, y, sz + dz, Material.DARK_OAK_FENCE);
                    }
                }
            }
        }
        set(sx, fy + 1, sz, goods[random.nextInt(goods.length)]);
        set(sx, fy + 2, sz, Bukkit.createBlockData(Material.LANTERN, b -> ((Lantern) b).setHanging(false)));
    }

    /** A leafy tree (persistent azalea leaves, so they never decay), for colour against all that stone. */
    private void greenTree(int tx, int tz) {
        int top = fy + 6 + random.nextInt(3);
        for (int y = fy + 1; y <= top; y++) {
            set(tx, y, tz, Material.DARK_OAK_LOG);
        }
        BlockData leaves = Bukkit.createBlockData("minecraft:azalea_leaves[persistent=true]");
        BlockData flowering = Bukkit.createBlockData("minecraft:flowering_azalea_leaves[persistent=true]");
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = -2; dy <= 2; dy++) {
                    double d = Math.sqrt(dx * dx + dz * dz + dy * dy * 1.6);
                    if (d <= 3.3 && !(dx == 0 && dz == 0 && dy < 1) && random.nextDouble() < 0.92) {
                        set(tx + dx, top + dy, tz + dz, random.nextDouble() < 0.3 ? flowering : leaves);
                    }
                }
            }
        }
        set(tx, fy, tz, Material.ROOTED_DIRT);
    }

    /** A 13-high knight on a plinth, holding a glowing sword, facing the avenue it guards. */
    private void statue(int sx, int sz, BlockFace facing) {
        int fx = facing.getModX();
        int fz = facing.getModZ();
        int px = fz != 0 ? 1 : 0; // across the statue's shoulders
        int pz = fx != 0 ? 1 : 0;
        for (int a = -2; a <= 2; a++) {
            for (int b = -2; b <= 2; b++) {
                boolean corner = Math.abs(a) == 2 && Math.abs(b) == 2;
                for (int y = fy + 1; y <= fy + 2; y++) {
                    set(sx + a, y, sz + b, corner ? Material.GILDED_BLACKSTONE : Material.POLISHED_BLACKSTONE_BRICKS);
                }
            }
        }
        for (int s : new int[]{-1, 1}) { // legs
            for (int y = fy + 3; y <= fy + 6; y++) {
                set(sx + px * s, y, sz + pz * s, Material.DEEPSLATE_TILES);
            }
        }
        for (int s = -1; s <= 1; s++) { // torso
            for (int y = fy + 7; y <= fy + 10; y++) {
                set(sx + px * s, y, sz + pz * s, s == 0 && y == fy + 9 ? Material.RED_NETHER_BRICKS : Material.POLISHED_BLACKSTONE);
            }
        }
        for (int s : new int[]{-2, 2}) { // arms, reaching forward to the hilt
            for (int y = fy + 8; y <= fy + 10; y++) {
                set(sx + px * s, y, sz + pz * s, Material.DEEPSLATE_TILES);
            }
            set(sx + px * s + fx, fy + 8, sz + pz * s + fz, Material.DEEPSLATE_TILES);
        }
        set(sx, fy + 11, sz, Material.CHISELED_DEEPSLATE); // head
        set(sx, fy + 12, sz, Material.CHISELED_DEEPSLATE);
        set(sx + px, fy + 12, sz + pz, Material.GILDED_BLACKSTONE); // helmet crest
        set(sx - px, fy + 12, sz - pz, Material.GILDED_BLACKSTONE);
        set(sx, fy + 13, sz, Material.GILDED_BLACKSTONE);
        for (int y = fy + 3; y <= fy + 10; y++) { // the sword, point down in front
            set(sx + fx, y, sz + fz, y == fy + 8 ? Material.GOLD_BLOCK : Material.END_ROD);
        }
        set(sx + fx + px, fy + 8, sz + fz + pz, Material.GOLD_BLOCK); // crossguard
        set(sx + fx - px, fy + 8, sz + fz - pz, Material.GOLD_BLOCK);
    }

    /** Behind the portal: a stepped dais with a gold throne, a crown above it and banners; a red carpet runs through the hall. */
    private void throneRoom() {
        int back = -(KEEP - 2); // the hall's north wall is just behind
        for (int dz = back; dz <= back + 4; dz++) {
            for (int dx = -5; dx <= 5; dx++) {
                set(dx, fy + 1, dz, Math.abs(dx) == 5 || dz == back + 4 ? Material.POLISHED_BLACKSTONE_BRICKS : Material.POLISHED_DEEPSLATE);
                if (dz <= back + 2 && Math.abs(dx) <= 3) {
                    set(dx, fy + 2, dz, Math.abs(dx) == 3 || dz == back + 2 ? Material.POLISHED_BLACKSTONE_BRICKS : Material.RED_NETHER_BRICKS);
                }
            }
        }
        BlockData step = Bukkit.createBlockData(Material.POLISHED_BLACKSTONE_STAIRS, b -> {
            ((Stairs) b).setFacing(BlockFace.NORTH); // rising toward the throne
            ((Bisected) b).setHalf(Bisected.Half.BOTTOM);
        });
        for (int dx = -4; dx <= 4; dx++) {
            set(dx, fy + 1, back + 5, step); // onto the dais from the hall
        }
        for (int dx = -2; dx <= 2; dx++) {
            set(dx, fy + 2, back + 3, step); // onto the upper tier
        }
        set(0, fy + 3, back + 1, Bukkit.createBlockData(Material.POLISHED_BLACKSTONE_STAIRS, b -> {
            ((Stairs) b).setFacing(BlockFace.NORTH); // the seat, facing the hall
            ((Bisected) b).setHalf(Bisected.Half.BOTTOM);
        }));
        for (int s : new int[]{-1, 1}) {
            set(s, fy + 3, back + 1, Material.GOLD_BLOCK); // arms
            set(s, fy + 4, back + 1, Material.LANTERN);
        }
        for (int y = fy + 3; y <= fy + 7; y++) {
            set(0, y, back, y >= fy + 6 ? Material.GILDED_BLACKSTONE : Material.GOLD_BLOCK); // backrest
        }
        for (int s : new int[]{-1, 1}) { // crown points either side of the backrest top
            set(s, fy + 7, back, Material.GOLD_BLOCK);
            set(s, fy + 8, back, Material.GOLD_BLOCK);
        }
        set(0, fy + 8, back, Material.REDSTONE_BLOCK); // the jewel
        for (int s : new int[]{-3, 3}) {
            banner(s, fy + 8, back, BlockFace.SOUTH, true);
            set(s, fy + 3, back + 2, Material.SOUL_CAMPFIRE);
        }
        BlockData carpet = Material.RED_CARPET.createBlockData();
        for (int dz = back + 6; dz <= KEEP - 2; dz++) {
            if (Math.abs(dz) <= 1) {
                continue; // the portal and its steps
            }
            for (int dx = -1; dx <= 1; dx++) {
                if (block(dx, fy + 1, dz).isEmpty()) {
                    set(dx, fy + 1, dz, carpet);
                }
            }
        }
    }

    /** A gallery ring halfway up the hall: corbelled columns, a railing with lanterns, bookshelves against the walls. */
    private void balcony() {
        int y = fy + 16;
        int in = KEEP - 2;
        for (int dx = -in; dx <= in; dx++) {
            for (int dz = -in; dz <= in; dz++) {
                int edge = Math.max(Math.abs(dx), Math.abs(dz));
                if (edge >= in - 1) {
                    set(dx, y, dz, Material.POLISHED_DEEPSLATE);
                    if (edge == in && (dx + dz) % 3 != 0) {
                        set(dx, y + 1, dz, Material.BOOKSHELF);
                        set(dx, y + 2, dz, Material.BOOKSHELF);
                    }
                } else if (edge == in - 2) {
                    set(dx, y + 1, dz, (dx + dz) % 4 == 0 ? Material.LANTERN : Material.POLISHED_BLACKSTONE_WALL);
                    if ((dx + dz) % 4 == 0) {
                        set(dx, y + 1, dz, Material.POLISHED_BLACKSTONE_WALL);
                        set(dx, y + 2, dz, Material.LANTERN);
                    }
                }
            }
        }
        for (int[] c : new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
            for (int h = fy + 1; h < y; h++) {
                set(c[0] * (in - 2), h, c[1] * (in - 2), h == y - 1 ? Material.CHISELED_POLISHED_BLACKSTONE : Material.POLISHED_BLACKSTONE_BRICKS);
            }
        }
    }

    /** A tall red banner of the empire on every face of the keep, above the arch: black border, a golden sword. */
    private void imperialBanners() {
        int plane = KEEP + 1;
        for (BlockFace face : SIDES) {
            for (int along = -4; along <= 4; along++) {
                for (int h = 13; h <= 30; h++) {
                    int a = Math.abs(along);
                    Material m;
                    if (h == 30) {
                        m = Material.POLISHED_BLACKSTONE_BRICKS; // the rod it hangs from
                    } else if (a == 4) {
                        continue;
                    } else if (h - 13 < 3 - a) {
                        continue; // the swallow-tail point at the bottom
                    } else if (a == 3 || h == 29) {
                        m = Material.BLACK_WOOL;
                    } else if (along == 0 && h >= 15 && h <= 28 || h == 25 && a <= 2) {
                        // a sword pointing down: long blade, the crossguard high up, a short grip and a gold pommel
                        m = h == 28 || (h == 25 && a == 2) ? Material.GOLD_BLOCK : h == 27 ? Material.BROWN_WOOL : Material.YELLOW_WOOL;
                    } else {
                        m = Material.RED_WOOL;
                    }
                    set(face.getModX() * plane + perpX(face) * along, fy + h, face.getModZ() * plane + perpZ(face) * along, m);
                }
            }
        }
    }

    /** The meadow outside the walls: mossy boulders, bushes and patches of flowers. */
    private void meadowDetails() {
        for (int i = 0; i < 70; i++) {
            int[] at = polar(OUTER + 6 + random.nextInt(ISLAND - OUTER - 12), random.nextDouble() * 360);
            if (Math.min(Math.abs(at[0]), Math.abs(at[1])) <= AVENUE + 2 || block(at[0], fy, at[1]).isEmpty()) {
                continue;
            }
            switch (i % 3) {
                case 0 -> { // a boulder
                    double size = 1.2 + random.nextDouble() * 1.4;
                    for (int dx = -3; dx <= 3; dx++) {
                        for (int dz = -3; dz <= 3; dz++) {
                            for (int dy = 0; dy <= 2; dy++) {
                                if (Math.sqrt(dx * dx + dz * dz + dy * dy * 1.8) <= size) {
                                    set(at[0] + dx, fy + 1 + dy, at[1] + dz, pick(Material.MOSSY_COBBLESTONE, 0.4, random.nextBoolean() ? Material.ANDESITE : Material.COBBLESTONE));
                                }
                            }
                        }
                    }
                }
                case 1 -> { // a bush
                    BlockData leaves = Bukkit.createBlockData("minecraft:azalea_leaves[persistent=true]");
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            if (random.nextDouble() < 0.8) {
                                set(at[0] + dx, fy + 1, at[1] + dz, leaves);
                            }
                        }
                    }
                    set(at[0], fy + 2, at[1], Bukkit.createBlockData("minecraft:flowering_azalea_leaves[persistent=true]"));
                }
                default -> { // flowers
                    Material[] flowers = {Material.POPPY, Material.CORNFLOWER, Material.OXEYE_DAISY, Material.ALLIUM, Material.AZURE_BLUET, Material.RED_TULIP};
                    for (int k = 0; k < 10; k++) {
                        int fx = at[0] + random.nextInt(5) - 2;
                        int fz = at[1] + random.nextInt(5) - 2;
                        if (block(fx, fy + 1, fz).isEmpty() && block(fx, fy, fz).getType() == Material.GRASS_BLOCK) {
                            set(fx, fy + 1, fz, flowers[random.nextInt(flowers.length)]);
                        }
                    }
                }
            }
        }
    }

    /** An airship of the empire moored at the east overlook: a wooden hull, a mast, a striped balloon on chains, a gangplank. */
    private void airship() {
        int cx = ISLAND + 12;
        int deck = fy;
        for (int i = -13; i <= 13; i++) {
            int w = (int) Math.round(3.6 * Math.sqrt(Math.max(0, 1 - Math.pow(i / 13.5, 2))));
            for (int dx = -w; dx <= w; dx++) {
                set(cx + dx, deck, i, Material.SPRUCE_PLANKS);
                if (Math.abs(dx) == w) {
                    set(cx + dx, deck + 1, i, Material.DARK_OAK_FENCE);
                }
                for (int down = 1; down <= 3; down++) {
                    if (Math.abs(dx) <= w - down) {
                        set(cx + dx, deck - down, i, down == 3 ? Material.DARK_OAK_LOG : Material.DARK_OAK_PLANKS);
                    }
                }
                if (Math.abs(dx) == w) {
                    set(cx + dx, deck - 1, i, Material.DARK_OAK_PLANKS);
                }
            }
        }
        set(cx, deck, 14, Material.DARK_OAK_LOG); // bowsprit
        set(cx, deck + 1, 15, Material.DARK_OAK_FENCE);
        for (int y = deck + 1; y <= deck + 9; y++) {
            set(cx, y, 0, Material.DARK_OAK_LOG); // mast
        }
        for (int dz = -12; dz <= 12; dz++) { // the balloon
            for (int dx = -6; dx <= 6; dx++) {
                for (int dy = -5; dy <= 5; dy++) {
                    double e = Math.pow(dz / 12.5, 2) + Math.pow(dx / 6.0, 2) + Math.pow(dy / 5.0, 2);
                    if (e <= 1 && e > 0.72) {
                        set(cx + dx, deck + 16 + dy, dz, Math.abs(dz) % 6 < 3 ? Material.RED_WOOL : Material.WHITE_WOOL);
                    }
                }
            }
        }
        for (int[] c : new int[][]{{3, 8}, {-3, 8}, {3, -8}, {-3, -8}}) { // rigging
            for (int y = deck + 1; y <= deck + 12; y++) {
                set(cx + c[0], y, c[1], Material.IRON_CHAIN);
            }
        }
        for (int y = deck + 1; y <= deck + 3; y++) { // propeller at the stern
            set(cx, y, -14, Material.DARK_OAK_FENCE);
        }
        set(cx - 1, deck + 2, -15, Material.SPRUCE_PLANKS);
        set(cx + 1, deck + 2, -15, Material.SPRUCE_PLANKS);
        set(cx, deck + 3, -15, Material.SPRUCE_PLANKS);
        set(cx, deck + 1, -15, Material.SPRUCE_PLANKS);
        for (int y : new int[]{deck + 2}) {
            set(cx, y, 4, Material.LANTERN);
            set(cx, y, -4, Material.LANTERN);
        }
        banner(cx, deck + 8, 1, BlockFace.SOUTH, true);
        // Gangplank from the overlook, through a gap in its railing, onto the deck.
        for (int x = ISLAND - 5; x <= cx - 3; x++) {
            for (int z = -1; z <= 1; z++) {
                set(x, fy, z, Math.abs(z) == 1 ? Material.DARK_OAK_PLANKS : Material.SPRUCE_PLANKS);
                set(x, fy + 1, z, Material.AIR);
            }
        }
        set(cx - 3, deck + 1, 0, Material.AIR);
    }

    /** Case vaults either side of the portal: a pedestal, candles in the case's colour, the vault on top. */
    private void caseVaults() {
        for (CaseVault vault : CaseVault.ALL) {
            int vx = vault.dx();
            int vz = vault.dz();
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    set(vx + a, fy, vz + b, Math.abs(a) + Math.abs(b) == 2 ? Material.GILDED_BLACKSTONE : Material.POLISHED_DEEPSLATE);
                    if (Math.abs(a) == 1 && Math.abs(b) == 1) {
                        set(vx + a, fy + 1, vz + b, Bukkit.createBlockData(vault.candle(), d -> {
                            ((Candle) d).setCandles(4);
                            ((Lightable) d).setLit(true);
                        }));
                    }
                }
            }
            set(vx, fy + 1, vz, Material.CHISELED_POLISHED_BLACKSTONE);
            BlockFace toPortal = vx > 0 ? BlockFace.WEST : BlockFace.EAST;
            set(vx, fy + 2, vz, Bukkit.createBlockData(Material.VAULT, d -> {
                ((Directional) d).setFacing(toPortal);
                ((org.bukkit.block.data.type.Vault) d).setOminous(vault.type().rank());
            }));
        }
    }

    /** A house: dark stone with log corners, warm windows, a red or slate gable roof, a door to the centre, sometimes a smoking chimney. */
    private void house(int hx, int hz) {
        int w = 3 + random.nextInt(2);
        int d = 3 + random.nextInt(2);
        int wallTop = fy + 4 + random.nextInt(3);
        Material wall = List.of(Material.DEEPSLATE_BRICKS, Material.TUFF_BRICKS, Material.POLISHED_BLACKSTONE_BRICKS, Material.MUD_BRICKS)
                .get(random.nextInt(4));
        Material roofStairs = random.nextDouble() < 0.6 ? Material.NETHER_BRICK_STAIRS : Material.DEEPSLATE_TILE_STAIRS;
        Material roofFull = roofStairs == Material.NETHER_BRICK_STAIRS ? Material.NETHER_BRICKS : Material.DEEPSLATE_TILES;
        boolean ridgeX = w >= d; // the roof ridge runs along the longer side
        for (int dx = -w; dx <= w; dx++) {
            for (int dz = -d; dz <= d; dz++) {
                boolean edgeX = Math.abs(dx) == w;
                boolean edgeZ = Math.abs(dz) == d;
                set(hx + dx, fy, hz + dz, edgeX || edgeZ ? Material.POLISHED_DEEPSLATE : Material.SPRUCE_PLANKS);
                for (int y = fy + 1; y <= wallTop; y++) {
                    if (!edgeX && !edgeZ) {
                        set(hx + dx, y, hz + dz, Material.AIR);
                        continue;
                    }
                    boolean corner = edgeX && edgeZ;
                    boolean window = !corner && (y == fy + 2 || y == fy + 3) && (edgeX ? Math.abs(dz) : Math.abs(dx)) % 2 == 1;
                    set(hx + dx, y, hz + dz, corner || y == wallTop ? Material.DARK_OAK_LOG : window ? Material.ORANGE_STAINED_GLASS : wall);
                }
            }
        }
        // Gable roof with a 1-block overhang.
        int half = ridgeX ? d : w;
        int length = ridgeX ? w : d;
        for (int k = 0; k <= half + 1; k++) {
            int s = half + 1 - k;
            int y = wallTop + 1 + k;
            for (int l = -length - 1; l <= length + 1; l++) {
                if (s == 0) {
                    setRoof(hx, hz, ridgeX, l, 0, y, Bukkit.createBlockData(roofStairs == Material.NETHER_BRICK_STAIRS ? Material.NETHER_BRICK_SLAB : Material.DEEPSLATE_TILE_SLAB,
                            b -> ((Slab) b).setType(Slab.Type.BOTTOM)));
                    continue;
                }
                for (int sign : new int[]{-1, 1}) {
                    BlockFace up = ridgeX ? (sign < 0 ? BlockFace.SOUTH : BlockFace.NORTH) : (sign < 0 ? BlockFace.EAST : BlockFace.WEST);
                    setRoof(hx, hz, ridgeX, l, s * sign, y, Bukkit.createBlockData(roofStairs, b -> {
                        ((Stairs) b).setFacing(up);
                        ((Bisected) b).setHalf(Bisected.Half.BOTTOM);
                    }));
                }
                // Gable ends are filled in.
                if (Math.abs(l) == length) {
                    for (int o = -s + 1; o <= s - 1; o++) {
                        setRoof(hx, hz, ridgeX, l, o, y, wall.createBlockData());
                    }
                }
            }
        }
        // Door facing the capital's centre.
        BlockFace front = towardCentre(hx, hz);
        int doorX = hx + front.getModX() * w;
        int doorZ = hz + front.getModZ() * d;
        for (Bisected.Half part : Bisected.Half.values()) {
            block(doorX, part == Bisected.Half.BOTTOM ? fy + 1 : fy + 2, doorZ).setBlockData(Bukkit.createBlockData(Material.DARK_OAK_DOOR, b -> {
                ((Door) b).setFacing(front);
                ((Door) b).setHalf(part);
            }), false);
        }
        block(hx, wallTop, hz).setBlockData(Bukkit.createBlockData(Material.LANTERN, b -> ((Lantern) b).setHanging(true)), false);
        if (random.nextDouble() < 0.6) { // something left by the door
            int sideX = front.getModZ() != 0 ? 1 : 0;
            int sideZ = front.getModX() != 0 ? 1 : 0;
            block(doorX + front.getModX() + sideX * 2, fy + 1, doorZ + front.getModZ() + sideZ * 2)
                    .setType(List.of(Material.BARREL, Material.HAY_BLOCK, Material.COMPOSTER, Material.FLOWER_POT).get(random.nextInt(4)), false);
        }
        if (random.nextDouble() < 0.5) {
            int cxh = hx + (ridgeX ? w - 1 : 0);
            int czh = hz + (ridgeX ? 0 : d - 1);
            for (int y = fy + 1; y <= wallTop + half + 2; y++) {
                block(cxh, y, czh).setType(Material.COBBLED_DEEPSLATE, false);
            }
            block(cxh, wallTop + half + 3, czh).setType(Material.CAMPFIRE, false);
        }
        furnish(hx, hz, w, d, front);
    }

    /**
     * Furniture inside a house, relative to its door: a bed in a back corner, a work corner (crafting table, furnace,
     * barrel) in the other, a bookshelf, a small table and a rug. Only fills empty cells, so walls and the chimney win.
     */
    private void furnish(int hx, int hz, int w, int d, BlockFace front) {
        BlockFace back = front.getOppositeFace();
        int bx = back.getModX();
        int bz = back.getModZ();
        int sx = bz != 0 ? 1 : 0; // along the back wall
        int sz = bx != 0 ? 1 : 0;
        int deep = (bx != 0 ? w : d) - 1;  // interior cells from the centre to the back wall
        int wide = (bx != 0 ? d : w) - 1;  // and to each side wall
        int y = fy + 1;
        java.util.function.BiFunction<Integer, Integer, int[]> cell = (a, b) -> new int[]{hx + bx * a + sx * b, hz + bz * a + sz * b};
        String facingBack = back.name().toLowerCase(java.util.Locale.ROOT);
        String facingFront = front.name().toLowerCase(java.util.Locale.ROOT);
        String[] colours = {"red", "blue", "green", "yellow", "purple", "cyan", "orange", "lime"};
        String bed = colours[random.nextInt(colours.length)];
        place(cell.apply(deep, -wide), y, "minecraft:" + bed + "_bed[facing=" + facingBack + ",part=head]");
        place(cell.apply(deep - 1, -wide), y, "minecraft:" + bed + "_bed[facing=" + facingBack + ",part=foot]");
        place(cell.apply(deep, wide), y, "minecraft:crafting_table");
        place(cell.apply(deep, wide - 1), y, "minecraft:furnace[facing=" + facingFront + "]");
        place(cell.apply(deep - 1, wide), y, "minecraft:barrel[facing=up]");
        place(cell.apply(0, wide), y, "minecraft:bookshelf");
        place(cell.apply(0, wide), y + 1, "minecraft:flower_pot");
        place(cell.apply(0, -wide), y, "minecraft:dark_oak_fence"); // a little table with a lantern on it
        place(cell.apply(0, -wide), y + 1, "minecraft:lantern");
        String rug = colours[random.nextInt(colours.length)] + "_carpet";
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 0; b++) {
                place(cell.apply(a, b), y, "minecraft:" + rug);
            }
        }
    }

    private void place(int[] xz, int y, String blockData) {
        Block block = block(xz[0], y, xz[1]);
        if (block.isEmpty()) {
            block.setBlockData(Bukkit.createBlockData(blockData), false);
        }
    }

    private void setRoof(int hx, int hz, boolean ridgeX, int along, int across, int y, BlockData data) {
        block(hx + (ridgeX ? along : across), y, hz + (ridgeX ? across : along)).setBlockData(data, false);
    }

    // ---------------------------------------------------------------- kiosks, lamps, light

    /** A carved shrine: stepped base, candle posts in the kiosk's colour. The floating icon and title are entities (Citadel). */
    private void shrine(Kiosk kiosk) {
        int kx = kiosk.dx();
        int kz = kiosk.dz();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int m = Math.abs(dx) + Math.abs(dz);
                if (m <= 3) {
                    set(kx + dx, fy, kz + dz, m == 3 ? Material.GILDED_BLACKSTONE : Material.POLISHED_DEEPSLATE);
                }
            }
        }
        set(kx, fy + 1, kz, Material.CHISELED_POLISHED_BLACKSTONE);
        set(kx, fy + 2, kz, Material.POLISHED_BLACKSTONE_WALL);
        for (BlockFace face : SIDES) {
            set(kx + face.getModX(), fy + 1, kz + face.getModZ(), Bukkit.createBlockData(Material.POLISHED_BLACKSTONE_STAIRS, b -> {
                ((Stairs) b).setFacing(face.getOppositeFace()); // steps rise toward the middle
                ((Bisected) b).setHalf(Bisected.Half.BOTTOM);
            }));
        }
        for (int[] c : new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
            set(kx + c[0], fy + 1, kz + c[1], Material.POLISHED_BLACKSTONE_WALL);
            set(kx + c[0], fy + 2, kz + c[1], Bukkit.createBlockData(kiosk.candle(), b -> {
                ((Candle) b).setCandles(3);
                ((Lightable) b).setLit(true);
            }));
        }
    }

    /** Lanterns on posts along the avenues, inside and outside the inner wall. */
    private void lampPosts() {
        for (BlockFace face : SIDES) {
            for (int depth = 16; depth <= OUTER - 6; depth += 8) {
                if (depth > INNER - 4 && depth < INNER + 7 || depth > 36 && depth < 42 || depth > 80 && depth < OUTER - 3) {
                    continue;
                }
                for (int p : new int[]{-AVENUE - 1, AVENUE + 1}) {
                    int dx = face.getModX() * depth + perpX(face) * p;
                    int dz = face.getModZ() * depth + perpZ(face) * p;
                    if (!block(dx, fy + 1, dz).isEmpty()) {
                        continue;
                    }
                    set(dx, fy + 1, dz, Material.POLISHED_BLACKSTONE_WALL);
                    set(dx, fy + 2, dz, Material.POLISHED_BLACKSTONE_WALL);
                    set(dx, fy + 3, dz, depth % 16 == 0 ? Material.SOUL_LANTERN : Material.LANTERN);
                    // A bench halfway to the next lamp, its back to the houses.
                    int bx = dx + face.getModX() * 4;
                    int bz = dz + face.getModZ() * 4;
                    BlockFace away = p > 0 ? (perpX(face) != 0 ? BlockFace.EAST : BlockFace.SOUTH) : (perpX(face) != 0 ? BlockFace.WEST : BlockFace.NORTH);
                    for (int l = -1; l <= 0; l++) {
                        int lx = bx + face.getModX() * l;
                        int lz = bz + face.getModZ() * l;
                        if (block(lx, fy + 1, lz).isEmpty() && !block(lx, fy, lz).isEmpty()) {
                            set(lx, fy + 1, lz, Bukkit.createBlockData(Material.DARK_OAK_STAIRS, b -> {
                                ((Stairs) b).setFacing(away);
                                ((Bisected) b).setHalf(Bisected.Half.BOTTOM);
                            }));
                        }
                    }
                }
            }
        }
    }

    /** Invisible light blocks over the streets and in the hall, so the capital never looks dark. */
    private void lights() {
        BlockData light = Bukkit.createBlockData(Material.LIGHT, d -> ((Light) d).setLevel(11));
        for (int dx = -OUTER; dx <= OUTER; dx += 7) {
            for (int dz = -OUTER; dz <= OUTER; dz += 7) {
                if (r(dx, dz) < OUTER - 1 && block(dx, fy + 1, dz).isEmpty() && !block(dx, fy, dz).isEmpty()) {
                    set(dx, fy + 1, dz, light);
                }
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    private void banner(int x, int y, int z, BlockFace facing, boolean tall) {
        Block b = block(x, y, z);
        if (!b.isEmpty() && !tall) {
            return; // never cut into a wall
        }
        b.setBlockData(Bukkit.createBlockData(Material.RED_WALL_BANNER, d -> ((Directional) d).setFacing(facing)), false);
        if (b.getState() instanceof Banner banner) {
            banner.setPatterns(List.of(new Pattern(DyeColor.BLACK, PatternType.BORDER),
                    new Pattern(DyeColor.BLACK, PatternType.SKULL), new Pattern(DyeColor.ORANGE, PatternType.TRIANGLES_BOTTOM)));
            banner.update(true, false);
        }
    }

    static BlockFace towardCentre(int dx, int dz) {
        if (Math.abs(dx) > Math.abs(dz)) {
            return dx > 0 ? BlockFace.WEST : BlockFace.EAST;
        }
        return dz > 0 ? BlockFace.NORTH : BlockFace.SOUTH;
    }

    private static int perpX(BlockFace face) {
        return face.getModZ() != 0 ? 1 : 0;
    }

    private static int perpZ(BlockFace face) {
        return face.getModX() != 0 ? 1 : 0;
    }

    /** Which of n equal slices of the circle (dx, dz) falls in, counting clockwise from north. */
    static int angleStep(int dx, int dz, int n) {
        double a = Math.atan2(dx, -dz);
        return (int) Math.floor((a + Math.PI) / (2 * Math.PI) * n) % n;
    }

    static double r(int dx, int dz) {
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Smooth deterministic noise in about [-1, 1]. */
    static double noise(int x, int z, double f) {
        return (Math.sin(x * f + 1.3) * Math.cos(z * f * 0.8 + 0.7) + Math.sin((x + z) * f * 0.55 + 2.1)) / 2;
    }

    private Material pick(Material usual, double chance, Material other) {
        return random.nextDouble() < chance ? other : usual;
    }

    private Block block(int dx, int y, int dz) {
        return world.getBlockAt(dx, y, dz);
    }

    private void set(int dx, int y, int dz, Material material) {
        block(dx, y, dz).setType(material, false);
    }

    private void set(int dx, int y, int dz, BlockData data) {
        block(dx, y, dz).setBlockData(data, false);
    }
}
