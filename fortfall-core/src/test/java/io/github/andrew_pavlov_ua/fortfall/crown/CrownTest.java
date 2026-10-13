package io.github.andrew_pavlov_ua.fortfall.crown;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CrownTest {

    @Test
    void powerIsLevelsPlusTreasury() {
        assertEquals(3000, Crown.power(3, 99));
        assertEquals(3025, Crown.power(3, 2500));
    }

    @Test
    void hintsOnlyGiveTheArea() {
        assertEquals(0, Crown.area(40));
        assertEquals(1250, Crown.area(1180));
        assertEquals(-750, Crown.area(-800));
        assertEquals(250, Crown.area(125));
    }
}
