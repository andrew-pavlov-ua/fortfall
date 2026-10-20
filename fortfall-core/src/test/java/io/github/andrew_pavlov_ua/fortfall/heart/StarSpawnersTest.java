package io.github.andrew_pavlov_ua.fortfall.heart;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StarSpawnersTest {

    @Test
    void chanceGrowsWithTheStack() {
        assertTrue(StarSpawners.found(1, 0.001, 0.0009));
        assertFalse(StarSpawners.found(1, 0.001, 0.0011));
        assertTrue(StarSpawners.found(10, 0.001, 0.0099));
        assertFalse(StarSpawners.found(10, 0.001, 0.0101));
        assertTrue(StarSpawners.found(5000, 0.001, 0.9999)); // capped at certain
    }
}
