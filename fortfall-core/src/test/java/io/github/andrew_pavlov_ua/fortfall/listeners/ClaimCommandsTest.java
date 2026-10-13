package io.github.andrew_pavlov_ua.fortfall.listeners;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClaimCommandsTest {

    @Test
    void subcommandsBecomeGriefPreventionCommands() {
        assertEquals("/abandonclaim", ClaimCommands.rewrite("/claim delete"));
        assertEquals("/trust Steve", ClaimCommands.rewrite("/claim trust Steve"));
        assertEquals("/adjustbonusclaimblocks Steve 500", ClaimCommands.rewrite("/CLAIM Blocks Steve 500"));
        assertEquals("/claimslist", ClaimCommands.rewrite("/griefprevention:claim list"));
    }

    @Test
    void plainClaimStaysGriefPreventions() {
        assertNull(ClaimCommands.rewrite("/claim"));
        assertNull(ClaimCommands.rewrite("/claim 10"));
        assertNull(ClaimCommands.rewrite("/claims list"));
        assertNull(ClaimCommands.rewrite("/home delete"));
    }

    @Test
    void help() {
        assertTrue(ClaimCommands.isHelp("/claim help"));
        assertFalse(ClaimCommands.isHelp("/claim"));
    }
}
