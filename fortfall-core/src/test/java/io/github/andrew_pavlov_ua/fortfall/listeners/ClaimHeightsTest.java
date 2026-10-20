package io.github.andrew_pavlov_ua.fortfall.listeners;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ClaimHeightsTest {

    @Test
    void blocksMustBeAWholeNumberInRange() {
        assertEquals(64, ClaimHeights.parseHeight("64", 8, 128));
        assertEquals(8, ClaimHeights.parseHeight("8", 8, 128));
        assertEquals(0, ClaimHeights.parseHeight("0", 0, 128));
        assertEquals(128, ClaimHeights.parseHeight("128", 8, 128));
        assertNull(ClaimHeights.parseHeight("7", 8, 128));
        assertNull(ClaimHeights.parseHeight("129", 8, 128));
        assertNull(ClaimHeights.parseHeight("high", 8, 128));
    }

    @Test
    void shovelCornersSetTheTop() {
        // GP sinks both corners 5 blocks; clicked at Y 64 and Y 90 -> stored 59 and 85
        assertEquals(90, ClaimHeights.topFromCorners(59, 85, 5));
        // flat claim, both clicked at Y 64: still 8 blocks above
        assertEquals(72, ClaimHeights.topFromCorners(59, 59, 5));
    }
}
