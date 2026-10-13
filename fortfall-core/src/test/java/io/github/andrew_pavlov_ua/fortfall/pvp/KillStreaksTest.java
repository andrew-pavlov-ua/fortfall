package io.github.andrew_pavlov_ua.fortfall.pvp;

import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class KillStreaksTest {

    @Test
    void announcedAtThreeFiveTenThenEveryFive() {
        assertArrayEquals(new int[]{3, 5, 10, 15, 20}, IntStream.rangeClosed(1, 22).filter(KillStreaks::announce).toArray());
    }
}
