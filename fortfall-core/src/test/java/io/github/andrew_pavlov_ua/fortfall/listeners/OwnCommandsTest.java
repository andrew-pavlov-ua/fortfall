package io.github.andrew_pavlov_ua.fortfall.listeners;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class OwnCommandsTest {

    @Test
    void recipesGoesToFortfall() {
        assertEquals("/fortfallcore:recipes", OwnCommands.rewrite("/recipes"));
        assertEquals("/fortfallcore:recipes", OwnCommands.rewrite("/RECIPES"));
    }

    @Test
    void othersUntouched() {
        assertNull(OwnCommands.rewrite("/recipe"));
        assertNull(OwnCommands.rewrite("/shop"));
    }
}
