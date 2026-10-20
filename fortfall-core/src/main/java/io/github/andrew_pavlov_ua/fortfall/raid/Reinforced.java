package io.github.andrew_pavlov_ua.fortfall.raid;

import java.util.List;
import java.util.UUID;

/**
 * A Reinforced Obsidian block's state, stored as "uuid;tier;damage;checked;hitAt" in the chunk.
 * checked: when upkeep last ran for it; hitAt: when a charge last hit it (epoch millis, 0 = never).
 */
public record Reinforced(UUID owner, int tier, int damage, long checked, long hitAt) {

    public Reinforced(UUID owner, int tier, int damage) {
        this(owner, tier, damage, 0, 0);
    }

    public Reinforced hit(int hits, long now) {
        return new Reinforced(owner, tier, damage + hits, checked, now);
    }

    /** A damaged block can't be picked up (and placed back undamaged) until the raid has been over for lockMillis. */
    public boolean repairLocked(long now, long lockMillis) {
        return damage > 0 && now - hitAt < lockMillis;
    }

    /** Upkeep: with no Heart guarding it, the block loses one tier (down to I) per upkeepMillis. */
    public Reinforced upkeep(boolean guarded, long now, long upkeepMillis) {
        if (tier <= 1) {
            return this;
        }
        if (guarded || checked == 0) {
            return new Reinforced(owner, tier, damage, now, hitAt);
        }
        long drops = (now - checked) / upkeepMillis;
        return drops <= 0 ? this : new Reinforced(owner, (int) Math.max(1, tier - drops), damage, checked + drops * upkeepMillis, hitAt);
    }

    /**
     * Strength counts the block's tier only up to the level of the Heart guarding it (no Heart: tier I), so a
     * cracked Heart weakens every wall around it. tierHits: hits each tier takes, tier I first.
     */
    public static int effectiveTier(int tier, int heartLevel) {
        return Math.max(1, Math.min(tier, heartLevel));
    }

    public boolean destroyed(List<Integer> tierHits, int heartLevel) {
        return damage >= hitsFor(tierHits, effectiveTier(tier, heartLevel));
    }

    public int hitsLeft(List<Integer> tierHits, int heartLevel) {
        return Math.max(0, hitsFor(tierHits, effectiveTier(tier, heartLevel)) - damage);
    }

    static int hitsFor(List<Integer> tierHits, int tier) {
        return tierHits.isEmpty() ? 3 : tierHits.get(Math.min(tier, tierHits.size()) - 1);
    }

    public String encode() {
        return owner + ";" + tier + ";" + damage + ";" + checked + ";" + hitAt;
    }

    public static Reinforced parse(String raw) {
        String[] parts = raw.split(";");
        if (parts.length == 2) { // before tiers: "uuid;hitsLeft" out of the old default of 3
            return new Reinforced(UUID.fromString(parts[0]), 1, Math.max(0, 3 - Integer.parseInt(parts[1])));
        }
        return new Reinforced(UUID.fromString(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]),
                parts.length > 3 ? Long.parseLong(parts[3]) : 0, parts.length > 4 ? Long.parseLong(parts[4]) : 0);
    }
}
