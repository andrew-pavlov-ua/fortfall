package io.github.andrew_pavlov_ua.fortfall.anticheat;

import java.util.ArrayDeque;
import java.util.Deque;

/** One player's recently mined ores. Ore blocks within 2 blocks of an earlier one count as the same vein. */
final class VeinCounter {
    private record Mined(String ore, String world, int x, int y, int z, long at, boolean newVein) {}

    private final Deque<Mined> recent = new ArrayDeque<>();

    /** Records a mined ore and returns how many veins of that ore were started within the window. */
    int record(String ore, String world, int x, int y, int z, long now, long windowMillis) {
        while (!recent.isEmpty() && recent.peekFirst().at() < now - windowMillis) {
            recent.pollFirst();
        }
        boolean newVein = recent.stream().noneMatch(m -> m.ore().equals(ore) && m.world().equals(world)
                && Math.abs(m.x() - x) <= 2 && Math.abs(m.y() - y) <= 2 && Math.abs(m.z() - z) <= 2);
        recent.addLast(new Mined(ore, world, x, y, z, now, newVein));
        return (int) recent.stream().filter(m -> m.newVein() && m.ore().equals(ore)).count();
    }
}
