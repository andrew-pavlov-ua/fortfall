package io.github.andrew_pavlov_ua.fortfall.daily;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DailyRewardTest {
    private static final long HOUR = 3_600_000L;

    @Test
    void streakGrowsDailyCapsAtSevenAndResetsAfterTwoDays() {
        assertEquals(1, DailyReward.nextStreak(0, 0, 100 * HOUR));
        assertEquals(4, DailyReward.nextStreak(3, 100 * HOUR, 121 * HOUR));
        assertEquals(7, DailyReward.nextStreak(7, 100 * HOUR, 121 * HOUR));
        assertEquals(1, DailyReward.nextStreak(5, 100 * HOUR, 149 * HOUR));
    }

    @Test
    void rewardGrowsWithTheStreak() {
        assertEquals(500, DailyReward.reward(1, 500, 250));
        assertEquals(2000, DailyReward.reward(7, 500, 250));
    }
}
