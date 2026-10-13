package io.github.andrew_pavlov_ua.fortfall.menus;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StatsMenuTest {

    @Test
    void killDeathRatio() {
        assertEquals("5", StatsMenu.kd(5, 0));
        assertEquals("2.50", StatsMenu.kd(5, 2));
    }
}
