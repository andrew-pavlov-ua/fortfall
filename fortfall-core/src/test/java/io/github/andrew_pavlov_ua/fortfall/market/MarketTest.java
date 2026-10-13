package io.github.andrew_pavlov_ua.fortfall.market;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MarketTest {

    @Test
    void sellingPushesThePriceDownToAFloor() {
        assertEquals(1.0, Market.multiplier(0, 150000, 0.4));
        assertEquals(0.5, Market.multiplier(150000, 150000, 0.4));
        assertEquals(0.4, Market.multiplier(10_000_000, 150000, 0.4));
    }

    @Test
    void pricesAreWholeDollarsAndNeverZero() {
        assertEquals(80, Market.price(80, 1.0));
        assertEquals(40, Market.price(80, 0.5));
        assertEquals(1, Market.price(2, 0.4));
        assertEquals(1, Market.price(1, 0.4));
    }
}
