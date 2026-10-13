package io.github.andrew_pavlov_ua.fortfall.pwarp;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PlayerWarpsTest {

    @Test
    void warpNamesAreShortSafeAndLowercase() {
        assertEquals("my_shop", PlayerWarps.clean(" My_Shop "));
        assertNull(PlayerWarps.clean("a"));
        assertNull(PlayerWarps.clean("way_too_long_name_x"));
        assertNull(PlayerWarps.clean("<red>shop"));
        assertNull(PlayerWarps.clean("shop.x"));
    }
}
