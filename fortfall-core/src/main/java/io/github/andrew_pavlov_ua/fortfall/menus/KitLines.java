package io.github.andrew_pavlov_ua.fortfall.menus;

/** Text helpers for kit contents (kept free of Essentials classes so they can be unit-tested). */
final class KitLines {

    private KitLines() {}

    /** "iron_helmet 1" -> "1x Iron Helmet"; Essentials' extra meta after the amount is dropped. */
    static String pretty(String line) {
        String[] parts = line.trim().split("\\s+");
        if (parts[0].equals("/cases") && parts.length >= 4) { // "/cases give {player} treasure 1" -> "1x Treasure Key"
            return (parts.length > 4 ? parts[4] : "1") + "x " + capital(parts[3]) + " Key";
        }
        String material = capital(parts[0].replace("minecraft:", "").replace('_', ' '));
        return parts.length > 1 && parts[1].matches("\\d+") ? parts[1] + "x " + material : material;
    }

    static String capital(String text) {
        StringBuilder out = new StringBuilder();
        for (String word : text.split(" ")) {
            if (!word.isEmpty()) {
                out.append(out.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
        }
        return out.toString();
    }
}
