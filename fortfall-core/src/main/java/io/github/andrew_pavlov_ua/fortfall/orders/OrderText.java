package io.github.andrew_pavlov_ua.fortfall.orders;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.util.List;
import java.util.Locale;

/** Text helpers for OrderWindows, kept free of DonutOrders classes so they can be unit-tested. */
final class OrderText {
    private static final String SMALL_CAPS = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ";

    private OrderText() {}

    /** Stairs, slabs and the like have no texture of their own: they show what they're made of. */
    static String blockTexture(String name) {
        String base = name.replaceAll("_(stairs|slab|wall|fence_gate|fence|button|pressure_plate)$", "");
        for (String wood : List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak", "bamboo", "crimson", "warped")) {
            if (base.equals(wood) && !name.equals(base)) {
                return wood + "_planks";
            }
        }
        if (base.endsWith("_wood") || base.endsWith("_hyphae")) {
            return base.replace("_wood", "_log").replace("_hyphae", "_stem");
        }
        if (base.endsWith("brick")) {
            return base + "s"; // stone_brick_stairs -> stone_bricks
        }
        return base;
    }

    /** DonutOrders writes prompts in small caps with & colours; this makes them plain lower-case text. */
    static String normalize(String prompt) {
        StringBuilder out = new StringBuilder();
        for (char c : readable(prompt).toLowerCase(Locale.ROOT).toCharArray()) {
            int i = SMALL_CAPS.indexOf(c);
            out.append(i >= 0 ? (char) ('a' + i) : c);
        }
        return out.toString();
    }

    static String readable(String prompt) {
        return PlainTextComponentSerializer.plainText().serialize(LegacyComponentSerializer.legacyAmpersand().deserialize(prompt.replace('§', '&')));
    }


    /** Creative-only items nobody can deliver, so nobody can order them. */
    static boolean orderable(String material) {
        return !material.endsWith("_SPAWN_EGG") && !material.contains("COMMAND_BLOCK") && !material.startsWith("INFESTED_")
                && !material.startsWith("STRUCTURE_") && !material.startsWith("TEST_") && !java.util.Set.of("JIGSAW", "BARRIER", "LIGHT",
                "DEBUG_STICK", "KNOWLEDGE_BOOK", "BEDROCK", "END_PORTAL_FRAME", "REINFORCED_DEEPSLATE", "BUDDING_AMETHYST",
                "PETRIFIED_OAK_SLAB", "SPAWNER", "TRIAL_SPAWNER", "VAULT", "FARMLAND", "DIRT_PATH", "FROGSPAWN", "CHORUS_PLANT").contains(material);
    }
}
