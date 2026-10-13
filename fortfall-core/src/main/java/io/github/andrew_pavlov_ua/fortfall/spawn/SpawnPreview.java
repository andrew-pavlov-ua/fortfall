package io.github.andrew_pavlov_ua.fortfall.spawn;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/** Admin/dev tool: draws the capital with block map colours. Isometric views from two corners plus a top-down map. */
final class SpawnPreview {
    private static final int T = 4;        // half the width of one block in the isometric view, px
    private static final int BELOW = CitadelBuilder.DEPTH; // the island underside
    private static final int ABOVE = CitadelBuilder.HEIGHT;

    private SpawnPreview() {}

    static void render(Location centre, int radius, File folder) throws IOException {
        ImageIO.write(iso(centre, radius, false), "png", new File(folder, "spawn-iso.png"));
        ImageIO.write(iso(centre, radius, true), "png", new File(folder, "spawn-iso-north.png"));
        ImageIO.write(top(centre, radius), "png", new File(folder, "spawn-top.png"));
    }

    /** Viewed from the south-east (or the north-west when flipped): nearer blocks are drawn later. */
    private static BufferedImage iso(Location c, int radius, boolean flip) {
        int size = radius * 2 + 1;
        int width = size * 2 * T + 2 * T;
        int height = size * T + (BELOW + ABOVE + 2) * T + 2 * T;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setColor(new java.awt.Color(135, 180, 230));
        g.fillRect(0, 0, width, height);
        World world = c.getWorld();
        int fy = c.getBlockY();
        for (int sum = -2 * radius; sum <= 2 * radius; sum++) {
            for (int y = fy - BELOW; y <= fy + ABOVE; y++) {
                for (int a = -radius; a <= radius; a++) {
                    int b = sum - a;
                    if (b < -radius || b > radius) {
                        continue;
                    }
                    int x = flip ? -a : a;
                    int z = flip ? -b : b;
                    Block block = world.getBlockAt(c.getBlockX() + x, y, c.getBlockZ() + z);
                    int rgb = colour(block);
                    if (rgb < 0) {
                        continue;
                    }
                    int sx = (a - b) * T + width / 2;
                    int sy = (a + b + 2 * radius) * T / 2 - (y - fy - ABOVE) * T + T;
                    cube(g, sx, sy, rgb);
                }
            }
        }
        g.dispose();
        return image;
    }

    private static void cube(Graphics2D g, int sx, int sy, int rgb) {
        g.setColor(shade(rgb, 1.0));
        g.fillPolygon(new int[]{sx, sx + T, sx, sx - T}, new int[]{sy, sy + T / 2, sy + T, sy + T / 2}, 4);
        g.setColor(shade(rgb, 0.78));
        g.fillPolygon(new int[]{sx - T, sx, sx, sx - T}, new int[]{sy + T / 2, sy + T, sy + 2 * T, sy + 3 * T / 2}, 4);
        g.setColor(shade(rgb, 0.6));
        g.fillPolygon(new int[]{sx, sx + T, sx + T, sx}, new int[]{sy + T, sy + T / 2, sy + 3 * T / 2, sy + 2 * T}, 4);
    }

    private static BufferedImage top(Location c, int radius) {
        int px = 6;
        int size = radius * 2 + 1;
        BufferedImage image = new BufferedImage(size * px, size * px, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        World world = c.getWorld();
        int fy = c.getBlockY();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                for (int y = fy + ABOVE; y >= fy - BELOW; y--) {
                    int rgb = colour(world.getBlockAt(c.getBlockX() + x, y, c.getBlockZ() + z));
                    if (rgb >= 0) {
                        g.setColor(shade(rgb, 0.75 + Math.clamp((y - fy) / 40.0, -0.2, 0.25)));
                        g.fillRect((x + radius) * px, (z + radius) * px, px, px);
                        break;
                    }
                }
            }
        }
        g.dispose();
        return image;
    }

    /** -1 = see-through. */
    private static int colour(Block block) {
        Material type = block.getType();
        if (type.isAir() || type == Material.LIGHT || type == Material.BARRIER) {
            return -1;
        }
        if (type.name().endsWith("GLASS") && type != Material.TINTED_GLASS) {
            return -1; // show what is under the glass (the lava ring)
        }
        switch (type) {
            case LAVA -> { return 0xFF6A00; }
            case NETHER_PORTAL -> { return 0x8A2BE2; }
            case BEACON -> { return 0x7FFFD4; }
            case CAMPFIRE -> { return 0xFFA500; }
            case SOUL_CAMPFIRE -> { return 0x40E0D0; }
            case SHROOMLIGHT -> { return 0xFFB347; }
            default -> { }
        }
        int rgb = block.getBlockData().getMapColor().asRGB();
        return rgb == 0 ? 0x555555 : rgb;
    }

    private static java.awt.Color shade(int rgb, double f) {
        int r = (int) Math.clamp(((rgb >> 16) & 0xFF) * f, 0, 255);
        int gr = (int) Math.clamp(((rgb >> 8) & 0xFF) * f, 0, 255);
        int b = (int) Math.clamp((rgb & 0xFF) * f, 0, 255);
        return new java.awt.Color(r, gr, b);
    }
}
