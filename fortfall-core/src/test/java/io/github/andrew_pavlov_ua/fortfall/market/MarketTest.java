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
    void pricesAreInCentsAndNeverZero() {
        assertEquals(80, Market.price(80, 1.0));
        assertEquals(40, Market.price(80, 0.5));
        assertEquals(0.8, Market.price(2, 0.4));
        assertEquals(0.02, Market.price(0.05, 0.4));
        assertEquals(0.01, Market.price(0.01, 0.4));
    }
}
