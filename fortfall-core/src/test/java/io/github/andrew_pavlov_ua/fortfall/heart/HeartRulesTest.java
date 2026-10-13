package io.github.andrew_pavlov_ua.fortfall.heart;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HeartRulesTest {
    private static final HeartRules RULES = new HeartRules(5, 60, 15, 3, 25, 2.5, 10, 1, 5000, 6, 48, 2, 1000, 5, Map.of());

    @Test
    void crackTimeGrowsWithLevelAndTriplesOffline() {
        assertEquals(60, RULES.crackSeconds(1, true));
        assertEquals(120, RULES.crackSeconds(5, true));
        assertEquals(180, RULES.crackSeconds(1, false));
    }

    @Test
    void higherLevelsLoseLess() {
        assertEquals(0.25, RULES.stealFraction(1), 1e-9);
        assertEquals(0.15, RULES.stealFraction(5), 1e-9);
    }

    @Test
    void interestIsOnePercentPerDayCapped() {
        assertEquals(100, RULES.interest(10_000, 86_400_000L), 1e-9);
        assertEquals(5000, RULES.interest(10_000_000, 86_400_000L), 1e-9);
        assertEquals(50, RULES.interest(10_000, 43_200_000L), 1e-9);
    }

    @Test
    void resonanceIsCapped() {
        assertEquals(3, RULES.effectiveLevel(2, 1));
        assertEquals(4, RULES.effectiveLevel(2, 5));
    }
}
