package io.github.andrew_pavlov_ua.fortfall.season;

import org.junit.jupiter.api.Test;

import java.time.YearMonth;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SeasonsTest {

    @Test
    void seasonOneIsOctober2026() {
        assertEquals(1, Seasons.number(YearMonth.of(2026, 10)));
        assertEquals(4, Seasons.number(YearMonth.of(2027, 1)));
    }

    @Test
    void theHighestPositiveScoreWins() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        assertEquals(b, Seasons.best(Map.of(a, 3L, b, 7L)).getKey());
        assertNull(Seasons.best(Map.of(a, 0L)));
        assertNull(Seasons.best(Map.of()));
    }
}
