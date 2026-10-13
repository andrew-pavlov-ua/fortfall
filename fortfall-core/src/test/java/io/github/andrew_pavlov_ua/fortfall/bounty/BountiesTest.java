package io.github.andrew_pavlov_ua.fortfall.bounty;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BountiesTest {

    @Test
    void amountsCanBeTypedTheWayPeopleType() {
        assertEquals(5000, Bounties.parse("5000"));
        assertEquals(5000, Bounties.parse("$5,000"));
        assertEquals(5000, Bounties.parse("5k"));
        assertEquals(1_500_000, Bounties.parse("1.5M"));
    }

    @Test
    void junkAndNonPositiveAmountsAreRejected() {
        assertTrue(Double.isNaN(Bounties.parse("lots")));
        assertTrue(Double.isNaN(Bounties.parse("-500")));
        assertTrue(Double.isNaN(Bounties.parse("0")));
        assertTrue(Double.isNaN(Bounties.parse("Infinity")));
        assertTrue(Double.isNaN(Bounties.parse("NaN")));
    }
}
