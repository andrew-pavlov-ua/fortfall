package io.github.andrew_pavlov_ua.fortfall.heart;

import io.github.andrew_pavlov_ua.fortfall.heart.HeartStore.Heart;
import org.bukkit.Location;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertSame;

class HeartStoreTest {
    private static Heart heart(int level, double treasury) {
        Heart heart = new Heart(UUID.randomUUID(), new Location(null, 0, 0, 0), level);
        heart.treasury = treasury;
        return heart;
    }

    @Test
    void mainHeartIsHighestLevelThenRichest() {
        Heart poorHigh = heart(3, 10), richLow = heart(2, 1_000_000), richHigh = heart(3, 500);
        assertSame(richHigh, List.of(poorHigh, richLow, richHigh).stream().max(HeartStore.STRONGEST).orElseThrow());
        assertSame(poorHigh, List.of(poorHigh, richLow).stream().max(HeartStore.STRONGEST).orElseThrow());
    }
}
