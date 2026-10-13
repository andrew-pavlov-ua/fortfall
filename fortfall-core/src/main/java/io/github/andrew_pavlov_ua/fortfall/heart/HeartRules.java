package io.github.andrew_pavlov_ua.fortfall.heart;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/** The Fortress Heart's numbers, read from the heart: config section. Pure so they can be unit-tested. */
public record HeartRules(int maxLevel, int crackBaseSeconds, int crackSecondsPerLevel, int offlineCrackMultiplier,
                         double stealBasePercent, double stealPercentPerLevel, double autoDepositPercent,
                         double dailyInterestPercent, double dailyInterestCap, int shieldHours, int resonanceRange,
                         int maxResonance, int claimBlocksPerLevel, double spawnerSpeedPerLevel,
                         Map<Integer, Upgrade> upgrades) {

    /** What it costs to reach a level. */
    public record Upgrade(double money, Map<Material, Integer> materials, int starShards) {}

    public static HeartRules from(@Nullable ConfigurationSection c) {
        ConfigurationSection s = c == null ? new org.bukkit.configuration.MemoryConfiguration() : c;
        Map<Integer, Upgrade> upgrades = new LinkedHashMap<>();
        ConfigurationSection levels = s.getConfigurationSection("upgrades");
        if (levels != null) {
            for (String key : levels.getKeys(false)) {
                ConfigurationSection level = levels.getConfigurationSection(key);
                Map<Material, Integer> materials = new LinkedHashMap<>();
                ConfigurationSection mats = level.getConfigurationSection("materials");
                if (mats != null) {
                    for (String material : mats.getKeys(false)) {
                        Material type = Material.matchMaterial(material);
                        if (type != null) {
                            materials.put(type, mats.getInt(material));
                        }
                    }
                }
                upgrades.put(Integer.parseInt(key), new Upgrade(level.getDouble("money"), materials, level.getInt("star-shards")));
            }
        }
        return new HeartRules(s.getInt("max-level", 5), s.getInt("crack-seconds", 60), s.getInt("crack-seconds-per-level", 15),
                s.getInt("offline-crack-multiplier", 3), s.getDouble("steal-percent", 25), s.getDouble("steal-percent-per-level", 2.5),
                s.getDouble("auto-deposit-percent", 10), s.getDouble("daily-interest-percent", 1), s.getDouble("daily-interest-cap", 5000),
                s.getInt("shield-hours", 6), s.getInt("resonance-range", 48), s.getInt("max-resonance", 2),
                s.getInt("claim-blocks-per-level", 1000), s.getDouble("spawner-speed-percent-per-level", 5), upgrades);
    }

    /** 60s at level I, +15s per level, x3 while the owner is offline. */
    public int crackSeconds(int level, boolean ownerOnline) {
        int seconds = crackBaseSeconds + crackSecondsPerLevel * (level - 1);
        return ownerOnline ? seconds : seconds * offlineCrackMultiplier;
    }

    /** Share of the Treasury a successful crack steals: 25% at level I down to 15% at V. */
    public double stealFraction(int level) {
        return Math.max(0, stealBasePercent - stealPercentPerLevel * (level - 1)) / 100.0;
    }

    /** Interest earned over a time span, capped per day. */
    public double interest(double treasury, long millis) {
        double days = millis / 86_400_000.0;
        return Math.min(treasury * dailyInterestPercent / 100.0, dailyInterestCap) * days;
    }

    /** Level counted for bonuses: own level plus friends' Hearts nearby (capped). Crack protection uses the real level. */
    public int effectiveLevel(int level, int friendHeartsNearby) {
        return level + Math.min(maxResonance, friendHeartsNearby);
    }

    public @Nullable Upgrade upgradeTo(int level) {
        return upgrades.get(level);
    }
}
