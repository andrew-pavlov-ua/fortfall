package io.github.andrew_pavlov_ua.fortfall.anticheat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class XrayWatchTest {
    private static final long WINDOW = 15 * 60_000L;

    @Test
    void blocksOfOneVeinCountOnce() {
        VeinCounter counter = new VeinCounter();
        assertEquals(1, counter.record("diamond", "world", 0, -50, 0, 0, WINDOW));
        assertEquals(1, counter.record("diamond", "world", 1, -50, 0, 1, WINDOW));
        assertEquals(1, counter.record("diamond", "world", 3, -51, 1, 2, WINDOW)); // chains via the previous block
        assertEquals(2, counter.record("diamond", "world", 20, -50, 0, 3, WINDOW));
        assertEquals(1, counter.record("emerald", "world", 21, -50, 0, 4, WINDOW)); // other ores are counted apart
    }

    @Test
    void oldVeinsLeaveTheWindow() {
        VeinCounter counter = new VeinCounter();
        counter.record("diamond", "world", 0, -50, 0, 0, WINDOW);
        assertEquals(1, counter.record("diamond", "world", 100, -50, 0, WINDOW + 1, WINDOW));
    }

    @Test
    void oreNames() {
        assertEquals("diamond", XrayWatch.oreName("DEEPSLATE_DIAMOND_ORE"));
        assertEquals("diamond", XrayWatch.oreName("DIAMOND_ORE"));
        assertEquals("ancient_debris", XrayWatch.oreName("ANCIENT_DEBRIS"));
    }
}
