package io.github.andrew_pavlov_ua.fortfall.spawn;

import io.github.andrew_pavlov_ua.fortfall.cases.Cases;
import org.bukkit.Material;

/** A case vault in the keep's hall, either side of the portal: right-click it to open (or preview) that case. */
record CaseVault(Cases.Type type, int dx, int dz, Material candle) {
    // Reward cases on the west side of the portal, the three rank cases on the east side.
    static final CaseVault[] ALL = {
            new CaseVault(Cases.Type.COSMETIC, -11, 5, Material.MAGENTA_CANDLE),
            new CaseVault(Cases.Type.TREASURE, -11, 0, Material.ORANGE_CANDLE),
            new CaseVault(Cases.Type.RAIDER, -11, -5, Material.RED_CANDLE),
            new CaseVault(Cases.Type.BRONZE_RANK, 11, 5, Material.BROWN_CANDLE),
            new CaseVault(Cases.Type.SILVER_RANK, 11, 0, Material.LIGHT_GRAY_CANDLE),
            new CaseVault(Cases.Type.GOLD_RANK, 11, -5, Material.YELLOW_CANDLE),
    };
}
