package io.github.andrew_pavlov_ua.fortfall.listeners;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class HomeCommandsTest {

    @Test
    void numericNamesBecomeHomeN() {
        assertEquals("/sethome home2", HomeCommands.rewrite("/sethome 2"));
        assertEquals("/home home2", HomeCommands.rewrite("/home 2"));
        assertEquals("/essentials:delhome home10", HomeCommands.rewrite("/essentials:delhome 10"));
        assertEquals("/home Steve:home3", HomeCommands.rewrite("/home Steve:3"));
    }

    @Test
    void otherCommandsAndNamesAreUntouched() {
        assertEquals("/home base", HomeCommands.rewrite("/home base"));
        assertEquals("/home", HomeCommands.rewrite("/home"));
        assertEquals("/tp 2", HomeCommands.rewrite("/tp 2"));
        assertEquals("/sethome base2", HomeCommands.rewrite("/sethome base2"));
    }

    @Test
    void bedHomesAreRefused() {
        assertNull(HomeCommands.rewrite("/home bed"));
        assertNull(HomeCommands.rewrite("/home Steve:bed"));
    }

    @Test
    void homeNamePlayerBecomesPlayerColonName() {
        assertEquals("/home Steve:base", HomeCommands.otherHome("/home base Steve"));
        assertEquals("/essentials:home Steve:2", HomeCommands.otherHome("/essentials:home 2 Steve"));
        assertEquals("Steve:home2", HomeCommands.rewrite(HomeCommands.otherHome("/home 2 Steve")).split(" ")[1]);
        assertNull(HomeCommands.otherHome("/home base"));
        assertNull(HomeCommands.otherHome("/home Steve:base x"));
        assertNull(HomeCommands.otherHome("/sethome base Steve"));
    }
}
