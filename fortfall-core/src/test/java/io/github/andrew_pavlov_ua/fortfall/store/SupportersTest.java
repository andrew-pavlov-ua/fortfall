package io.github.andrew_pavlov_ua.fortfall.store;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SupportersTest {

    @Test
    void goalBarFillsInTenths() {
        assertEquals("<green><dark_gray>■■■■■■■■■■ <white>0%", Supporters.bar(0));
        assertEquals("<green>■■■■■<dark_gray>■■■■■ <white>57%", Supporters.bar(57));
        assertEquals("<green>■■■■■■■■■■<dark_gray> <white>130%", Supporters.bar(130));
    }
}
