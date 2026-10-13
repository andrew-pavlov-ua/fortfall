package io.github.andrew_pavlov_ua.fortfall.clans;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ClansTest {

    @Test
    void tagsAreShortAndUpperCase() {
        assertEquals("WAR", Clans.cleanTag(" war "));
        assertEquals("FF2", Clans.cleanTag("ff2"));
        assertNull(Clans.cleanTag("W"));
        assertNull(Clans.cleanTag("TOOLONG"));
        assertNull(Clans.cleanTag("<red>"));
    }

    @Test
    void namesAreLettersNumbersAndSpaces() {
        assertEquals("War Hounds", Clans.cleanName("  War   Hounds "));
        assertNull(Clans.cleanName("ab"));
        assertNull(Clans.cleanName("<b>evil</b>"));
    }
}
