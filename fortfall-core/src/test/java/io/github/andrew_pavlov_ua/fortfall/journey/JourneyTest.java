package io.github.andrew_pavlov_ua.fortfall.journey;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JourneyTest {

    @Test
    void journeyPaysAboutOneStarterSpawner() {
        assertEquals(5850, Journey.total());
        assertTrue(Journey.total() < 7500 + 1500, "a new player still has to earn part of their first spawner");
    }

    @Test
    void stepIdsAreUnique() {
        assertEquals(Journey.STEPS.size(), new HashSet<>(Journey.STEPS.stream().map(Journey.Step::id).toList()).size());
    }
}
