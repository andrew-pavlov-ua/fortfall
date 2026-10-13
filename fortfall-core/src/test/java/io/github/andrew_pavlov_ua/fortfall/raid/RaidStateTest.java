package io.github.andrew_pavlov_ua.fortfall.raid;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RaidStateTest {

    @Test
    void reinforcedSurvivesUntilLastHit() {
        Reinforced block = new Reinforced(UUID.randomUUID(), 3);
        Reinforced afterTwo = Reinforced.parse(block.hit().encode()).hit();
        assertEquals(block.owner(), afterTwo.owner());
        assertEquals(1, afterTwo.hits());
        assertFalse(afterTwo.destroyed());
        assertTrue(afterTwo.hit().destroyed());
    }

    @Test
    void blockKeyRoundTripsNegativeCoordsAndUnderscoredKinds() {
        String key = BlockStore.keyName("reinforced_obsidian", -12, -64, 3000);
        assertArrayEquals(new int[]{-12, -64, 3000}, BlockStore.coords(key));
    }
}
