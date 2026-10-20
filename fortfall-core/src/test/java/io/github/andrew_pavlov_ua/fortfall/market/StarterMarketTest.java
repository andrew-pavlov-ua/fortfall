package io.github.andrew_pavlov_ua.fortfall.market;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class StarterMarketTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 13);

    @Test
    void closesOnceTheWeeklyAveragePeakReachesTheGoal() {
        assertTrue(StarterMarket.shouldClose(Map.of(TODAY, 20, TODAY.minusDays(1), 14, TODAY.minusDays(2), 12), TODAY, 15)); // avg 15.3
        assertFalse(StarterMarket.shouldClose(Map.of(TODAY, 16, TODAY.minusDays(1), 14, TODAY.minusDays(2), 12), TODAY, 15)); // avg 14
    }

    @Test
    void oneBusyDayIsNotEnough() {
        assertFalse(StarterMarket.shouldClose(Map.of(TODAY, 40, TODAY.minusDays(1), 30), TODAY, 15));
    }

    @Test
    void onlyTheLastSevenDaysCount() {
        assertFalse(StarterMarket.shouldClose(Map.of(TODAY.minusDays(7), 50, TODAY.minusDays(8), 50, TODAY.minusDays(9), 50), TODAY, 15));
    }
}
