package io.github.andrew_pavlov_ua.fortfall.orders;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrderTextTest {

    @Test
    void readsDonutOrdersSmallCapsPrompts() {
        assertTrue(OrderText.normalize("&eᴇɴᴛᴇʀ ᴛʜᴇ ᴀᴍᴏᴜɴᴛ ʏᴏᴜ ᴡᴀɴᴛ ᴛᴏ ʙᴜʏ (ᴏʀ &ccancel&e):").contains("amount"));
        assertTrue(OrderText.normalize("&eᴇɴᴛᴇʀ ᴘʀɪᴄᴇ ᴘᴇʀ ɪᴛᴇᴍ (ᴏʀ &ccancel&e):").contains("price"));
        assertTrue(OrderText.normalize("&eᴇɴᴛᴇʀ ᴀɴ ɪᴛᴇᴍ ɴᴀᴍᴇ ᴛᴏ ꜱᴇᴀʀᴄʜ (ᴏʀ &ccancel&e):").contains("search"));
    }

    @Test
    void blockIconsFallBackToWhatTheyAreMadeOf() {
        assertEquals("acacia_planks", OrderText.blockTexture("acacia_stairs"));
        assertEquals("stone_bricks", OrderText.blockTexture("stone_brick_wall"));
        assertEquals("oak_log", OrderText.blockTexture("oak_wood"));
        assertEquals("andesite", OrderText.blockTexture("andesite_slab"));
        assertEquals("stone", OrderText.blockTexture("stone"));
    }

    @Test
    void creativeOnlyItemsCantBeOrdered() {
        assertTrue(OrderText.orderable("DIAMOND") && OrderText.orderable("OAK_STAIRS") && OrderText.orderable("ELYTRA"));
        assertFalse(OrderText.orderable("ZOMBIE_SPAWN_EGG") || OrderText.orderable("CHAIN_COMMAND_BLOCK") || OrderText.orderable("BEDROCK"));
    }
}
