package io.github.andrew_pavlov_ua.fortfall.items;

import org.bukkit.Material;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

public enum CustomItem {
    BREACH_CHARGE(Material.TNT, "<red><b>Breach Charge", "Primes as soon as it is placed.", "Breaks obsidian and Reinforced Obsidian."),
    REINFORCED_OBSIDIAN(Material.OBSIDIAN, "<dark_purple><b>Reinforced Obsidian", "Raiders need several Breach Charges", "to break it. You mine your own in one go.",
            "Higher tiers are stronger, but only up to", "the level of the Heart guarding the claim.", "Upgrade: 7 around 2 catalysts (/recipes, ▶ arrow)."),
    CLAIM_ALARM(Material.BELL, "<yellow><b>Claim Alarm", "Warns you when explosives go off nearby.", "Explosion-proof."),
    BLOODFANG(Material.DIAMOND_SWORD, "<dark_red><b>Bloodfang", "Heals you for part of the damage you deal."),
    STORMCALLER(Material.DIAMOND_SWORD, "<aqua><b>Stormcaller", "Every few hits calls down lightning."),
    WINDBLADE(Material.DIAMOND_SWORD, "<white><b>Windblade", "Right-click to dash forward."),
    FROSTBITE(Material.DIAMOND_AXE, "<blue><b>Frostbite", "Hits slow the target."),
    RAIDER_HELMET(Material.IRON_HELMET, "<gold>Raider Helmet", Sets.RAIDER),
    RAIDER_CHESTPLATE(Material.IRON_CHESTPLATE, "<gold>Raider Chestplate", Sets.RAIDER),
    RAIDER_LEGGINGS(Material.IRON_LEGGINGS, "<gold>Raider Leggings", Sets.RAIDER),
    RAIDER_BOOTS(Material.IRON_BOOTS, "<gold>Raider Boots", Sets.RAIDER),
    GUARDIAN_HELMET(Material.DIAMOND_HELMET, "<dark_aqua>Guardian Helmet", Sets.GUARDIAN),
    GUARDIAN_CHESTPLATE(Material.DIAMOND_CHESTPLATE, "<dark_aqua>Guardian Chestplate", Sets.GUARDIAN),
    GUARDIAN_LEGGINGS(Material.DIAMOND_LEGGINGS, "<dark_aqua>Guardian Leggings", Sets.GUARDIAN),
    GUARDIAN_BOOTS(Material.DIAMOND_BOOTS, "<dark_aqua>Guardian Boots", Sets.GUARDIAN),
    SIEGE_PICKAXE(Material.DIAMOND_PICKAXE, "<gold><b>Mason's Pickaxe", "Mines obsidian and your own Reinforced", "Obsidian fast. Higher tiers dig faster.",
            "Upgrade it: /recipes, then the ▶ arrow."), // id kept from when it was a raid tool, so existing items still work
    STAR_SPAWNER(Material.SPAWNER, "<light_purple><b>Star Shard Spawner", "A Blaze spawner charged with 16 Star Shards.",
            "Drops 1-3 blaze rods per spawn (8x a Blaze one).", "While a player is near, it finds Star Shards for",
            "the Fortress Heart of the claim it stands in.", "1 spawner: about 1 shard every 7 hours.", "Stack of 50: about 1 every 8 minutes."),
    STAR_SHARD(Material.NETHER_STAR, "<light_purple><b>Star Shard", "Fell from the sky in a Starfall.", "Crafts top-tier Star items."),
    STAR_CHARGE(Material.TNT, "<light_purple><b>Star Charge", "A Breach Charge that hits twice:", "2 hits on Reinforced Obsidian."),
    STELLAR_PICKAXE(Material.NETHERITE_PICKAXE, "<light_purple><b>Stellar Pickaxe", "Mines 3x3 (sneak: 1 block).", "Ores drop already smelted."),
    ASTRAL_BLADE(Material.NETHERITE_SWORD, "<light_purple><b>Astral Blade", "Hits mark the target for 5s:", "it glows and takes +10% damage from everyone."),
    FORTRESS_HEART(Material.LODESTONE, "<gold><b>Fortress Heart", "Your base's soul. One per claim.", "Place it in your claim, then right-click it.");

    private static final class Sets {
        static final String RAIDER = "Full set: Speed I + Haste I";
        static final String GUARDIAN = "Full set: Resistance I";
    }

    private final Material material;
    private final String displayName;
    private final List<String> lore;

    CustomItem(Material material, String displayName, String... lore) {
        this.material = material;
        this.displayName = displayName;
        this.lore = List.of(lore);
    }

    public Material material() {
        return material;
    }

    public String displayName() {
        return displayName;
    }

    public List<String> lore() {
        return lore;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static @Nullable CustomItem fromId(String id) {
        try {
            return valueOf(id.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
