package io.github.andrew_pavlov_ua.fortfall.menus;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KitLinesTest {

    @Test
    void kitLinesReadLikeEnglish() {
        assertEquals("1x Iron Helmet", KitLines.pretty("iron_helmet 1"));
        assertEquals("1x Treasure Key", KitLines.pretty("/cases give {player} treasure 1"));
        assertEquals("32x Cooked Beef", KitLines.pretty("minecraft:cooked_beef 32 name:Steak"));
        assertEquals("Totem Of Undying", KitLines.pretty("totem_of_undying"));
    }
}
