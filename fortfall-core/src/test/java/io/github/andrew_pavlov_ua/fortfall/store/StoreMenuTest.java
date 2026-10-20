package io.github.andrew_pavlov_ua.fortfall.store;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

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

    @Test
    void highestOwnedRankWins() {
        List<String> ranks = List.of("vip", "vipplus", "elite", "overlord", "emperor");
        assertEquals("overlord", StoreMenu.highest(ranks, Set.of("vip", "vipplus", "elite", "overlord")::contains));
        assertNull(StoreMenu.highest(ranks, g -> false));
    }
}
