package io.github.andrew_pavlov_ua.fortfall.spawn;

import org.bukkit.Material;

/** A clickable shrine on the capital plaza. Position is an angle (0 = north, clockwise) on the kiosk ring; candles show its colour. */
public record Kiosk(String title, String color, Material candle, Material icon, String command, int angle) {
    static final int RING = 28;

    // South (180) is where players spawn, so the most useful kiosks sit either side of it.
    static final Kiosk[] ALL = {
            new Kiosk("MENU", "<white>", Material.WHITE_CANDLE, Material.RECOVERY_COMPASS, "menu", 208),
            new Kiosk("HOW TO PLAY", "<aqua>", Material.LIGHT_BLUE_CANDLE, Material.KNOWLEDGE_BOOK, "guide", 152),
            new Kiosk("SHOP", "<green>", Material.LIME_CANDLE, Material.EMERALD, "shop", 242),
            new Kiosk("AUCTION HOUSE", "<gold>", Material.ORANGE_CANDLE, Material.GOLD_INGOT, "ah", 118),
            new Kiosk("BUY ORDERS", "<yellow>", Material.YELLOW_CANDLE, Material.CHEST, "order", 298),
            new Kiosk("RANKS", "<light_purple>", Material.PURPLE_CANDLE, Material.NETHER_STAR, "ranks", 62),
            new Kiosk("RECIPES", "<gold>", Material.RED_CANDLE, Material.TNT, "recipes", 332),
            new Kiosk("SELL", "<green>", Material.GREEN_CANDLE, Material.SUNFLOWER, "sellgui", 28),
    };

    int dx() {
        return (int) Math.round(RING * Math.sin(Math.toRadians(angle)));
    }

    int dz() {
        return (int) Math.round(-RING * Math.cos(Math.toRadians(angle)));
    }
}
