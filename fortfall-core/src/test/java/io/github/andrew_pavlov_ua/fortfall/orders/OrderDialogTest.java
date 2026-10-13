package io.github.andrew_pavlov_ua.fortfall.orders;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class OrderDialogTest {

    @Test
    void acceptsPositiveAmountAndPrice() {
        assertNull(OrderDialog.validate("64", "12.5"));
        assertNull(OrderDialog.validate("1", "0.01"));
    }

    @Test
    void rejectsBadInput() {
        assertNotNull(OrderDialog.validate("0", "10"));
        assertNotNull(OrderDialog.validate("-5", "10"));
        assertNotNull(OrderDialog.validate("1.5", "10"));
        assertNotNull(OrderDialog.validate("64", "0"));
        assertNotNull(OrderDialog.validate("64", "abc"));
        assertNotNull(OrderDialog.validate("64", "NaN"));
        assertNotNull(OrderDialog.validate("64", "Infinity"));
    }
}
