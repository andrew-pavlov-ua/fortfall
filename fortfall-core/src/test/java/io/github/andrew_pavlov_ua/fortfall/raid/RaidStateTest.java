package io.github.andrew_pavlov_ua.fortfall.raid;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RaidStateTest {
    private static final List<Integer> HITS = List.of(3, 5, 7, 10, 14);

    @Test
    void reinforcedSurvivesUntilLastHit() {
        Reinforced block = new Reinforced(UUID.randomUUID(), 1, 0);
        Reinforced afterTwo = Reinforced.parse(block.hit(1, 0).encode()).hit(1, 0);
        assertEquals(block.owner(), afterTwo.owner());
        assertEquals(1, afterTwo.hitsLeft(HITS, 1));
        assertFalse(afterTwo.destroyed(HITS, 1));
        assertTrue(afterTwo.hit(1, 0).destroyed(HITS, 1));
    }

    @Test
    void heartLevelCapsTheTier() {
        Reinforced tierFive = new Reinforced(UUID.randomUUID(), 5, 0);
        assertEquals(14, tierFive.hitsLeft(HITS, 5));
        assertEquals(7, tierFive.hitsLeft(HITS, 3));
        assertEquals(3, tierFive.hitsLeft(HITS, 0)); // no Heart
        assertEquals(5, new Reinforced(UUID.randomUUID(), 2, 0).hitsLeft(HITS, 5)); // Heart can't raise a low tier
    }

    @Test
    void oldTwoPartRecordsStillParse() {
        UUID owner = UUID.randomUUID();
        Reinforced old = Reinforced.parse(owner + ";1");
        assertEquals(new Reinforced(owner, 1, 2), old);
        assertEquals(1, old.hitsLeft(HITS, 1));
    }

    @Test
    void ownerCantRepairADamagedBlockMidRaid() {
        long lock = 600_000L;
        Reinforced fresh = new Reinforced(UUID.randomUUID(), 2, 0);
        assertFalse(fresh.repairLocked(5_000_000L, lock));
        Reinforced hit = Reinforced.parse(fresh.hit(1, 5_000_000L).encode());
        assertTrue(hit.repairLocked(5_000_000L + lock - 1, lock));
        assertFalse(hit.repairLocked(5_000_000L + lock, lock));
    }

    @Test
    void wallsWithoutAHeartLoseATierPerUpkeepPeriod() {
        long day = 86_400_000L;
        Reinforced wall = new Reinforced(UUID.randomUUID(), 4, 1);
        Reinforced started = wall.upkeep(false, 1000, day);
        assertEquals(4, started.tier()); // first check only starts the clock
        assertEquals(started, started.upkeep(false, 1000 + day - 1, day));
        Reinforced twoDays = Reinforced.parse(started.upkeep(false, 1000 + 2 * day + 5, day).encode());
        assertEquals(2, twoDays.tier());
        assertEquals(1, twoDays.damage());
        assertEquals(1, twoDays.upkeep(false, 1000 + 30 * day, day).tier()); // never below I
        assertEquals(4, started.upkeep(true, 1000 + 9 * day, day).tier()); // a Heart stops decay
    }

    @Test
    void blockKeyRoundTripsNegativeCoordsAndUnderscoredKinds() {
        String key = BlockStore.keyName("reinforced_obsidian", -12, -64, 3000);
        assertArrayEquals(new int[]{-12, -64, 3000}, BlockStore.coords(key));
    }
}
