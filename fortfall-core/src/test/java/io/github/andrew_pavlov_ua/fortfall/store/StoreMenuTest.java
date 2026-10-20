package io.github.andrew_pavlov_ua.fortfall.store;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StoreMenuTest {

    @Test
    void craftingStoreKeepsItsOwnPaths() {
        assertEquals("store.links.cosmetic-5", StoreMenu.storePath("craftingstore", "store.links.cosmetic-5"));
        assertEquals("ranks.vip.store-link", StoreMenu.storePath("craftingstore", "ranks.vip.store-link"));
    }

    @Test
    void tebexReadsItsOwnLinks() {
        assertEquals("store.tebex.links.cosmetic-5", StoreMenu.storePath("tebex", "store.links.cosmetic-5"));
        assertEquals("store.tebex.links.vipplus", StoreMenu.storePath("Tebex", "ranks.vipplus.store-link"));
        assertEquals("ranks.vip.store-price", StoreMenu.storePath("tebex", "ranks.vip.store-price"));
    }
}
