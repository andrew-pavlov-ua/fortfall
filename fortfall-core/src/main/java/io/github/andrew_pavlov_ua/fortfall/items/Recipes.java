package io.github.andrew_pavlov_ua.fortfall.items;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.Plugin;

import static io.github.andrew_pavlov_ua.fortfall.items.CustomItem.*;

public final class Recipes {

    private Recipes() {}

    public static void registerAll(Plugin plugin, Items items) {
        // Raid items: offence needs a netherite scrap per charge, defence is iron-heavy.
        shaped(plugin, items, BREACH_CHARGE, 1, new String[]{"TIT", "INI", "TIT"},
                'T', Material.TNT, 'I', Material.IRON_BLOCK, 'N', Material.NETHERITE_SCRAP);
        shaped(plugin, items, REINFORCED_OBSIDIAN, 4, new String[]{"OIO", "ICI", "OIO"},
                'O', Material.OBSIDIAN, 'I', Material.IRON_BLOCK, 'C', Material.CRYING_OBSIDIAN);
        // Tiers II-V: 7 of the tier below and 2 catalysts make 7; the base block is the cheap part (4 per craft).
        Material[] wallCatalysts = {Material.GOLD_BLOCK, Material.DIAMOND_BLOCK, Material.NETHERITE_INGOT};
        for (int tier = 2; tier <= 5; tier++) {
            RecipeChoice catalyst = tier == 5 ? RecipeChoice.exactChoice(items.create(STAR_SHARD, 1)) : new RecipeChoice.MaterialChoice(wallCatalysts[tier - 2]);
            tier(plugin, items, REINFORCED_OBSIDIAN, tier, 7, new String[]{"BBB", "CBC", "BBB"},
                    'B', new RecipeChoice.MaterialChoice(REINFORCED_OBSIDIAN.material()), 'C', catalyst);
        }
        upgrade(plugin, items, SIEGE_PICKAXE, Material.NETHERITE_SCRAP, Material.OBSIDIAN, Material.IRON_BLOCK);
        // core / 3 sides / 4 corners around the tier below; tier V needs a Star Shard.
        Material[][] pickParts = {
                {Material.NETHERITE_SCRAP, Material.CRYING_OBSIDIAN, Material.GOLD_BLOCK},
                {Material.NETHERITE_INGOT, Material.CRYING_OBSIDIAN, Material.DIAMOND},
                {Material.NETHERITE_INGOT, Material.DIAMOND_BLOCK, Material.CRYING_OBSIDIAN},
                {null, Material.DIAMOND_BLOCK, Material.NETHERITE_SCRAP}};
        for (int tier = 2; tier <= 5; tier++) {
            Material[] parts = pickParts[tier - 2];
            RecipeChoice core = parts[0] == null ? RecipeChoice.exactChoice(items.create(STAR_SHARD, 1)) : new RecipeChoice.MaterialChoice(parts[0]);
            tier(plugin, items, SIEGE_PICKAXE, tier, 1, new String[]{"RNR", "ABA", "RAR"},
                    'N', core, 'A', new RecipeChoice.MaterialChoice(parts[1]), 'R', new RecipeChoice.MaterialChoice(parts[2]),
                    'B', new RecipeChoice.MaterialChoice(SIEGE_PICKAXE.material()));
        }
        shaped(plugin, items, CLAIM_ALARM, 1, new String[]{" R ", "GBG", " R "},
                'R', Material.REDSTONE_BLOCK, 'G', Material.GOLD_INGOT, 'B', Material.BELL);

        // Weapons: a netherite ingot plus late-game materials around the plain base item.
        upgrade(plugin, items, BLOODFANG, Material.NETHERITE_INGOT, Material.GHAST_TEAR, Material.REDSTONE_BLOCK);
        upgrade(plugin, items, STORMCALLER, Material.NETHERITE_INGOT, Material.LIGHTNING_ROD, Material.ECHO_SHARD);
        upgrade(plugin, items, WINDBLADE, Material.NETHERITE_INGOT, Material.BREEZE_ROD, Material.PHANTOM_MEMBRANE);
        upgrade(plugin, items, FROSTBITE, Material.NETHERITE_INGOT, Material.BLUE_ICE, Material.DIAMOND);
        for (CustomItem piece : new CustomItem[]{RAIDER_HELMET, RAIDER_CHESTPLATE, RAIDER_LEGGINGS, RAIDER_BOOTS}) {
            upgrade(plugin, items, piece, Material.NETHERITE_SCRAP, Material.EMERALD_BLOCK, Material.IRON_BLOCK);
        }
        for (CustomItem piece : new CustomItem[]{GUARDIAN_HELMET, GUARDIAN_CHESTPLATE, GUARDIAN_LEGGINGS, GUARDIAN_BOOTS}) {
            upgrade(plugin, items, piece, Material.NETHERITE_SCRAP, Material.DIAMOND_BLOCK, Material.CRYING_OBSIDIAN);
        }
        // Star tier: only from Star Shards (Starfall). Custom ingredients are matched exactly.
        RecipeChoice shard = RecipeChoice.exactChoice(items.create(STAR_SHARD, 1));
        star(plugin, items, STAR_CHARGE, new String[]{"TST", "TBT", "TST"},
                'S', shard, 'B', RecipeChoice.exactChoice(items.create(BREACH_CHARGE, 1)), 'T', new RecipeChoice.MaterialChoice(Material.TNT));
        star(plugin, items, STELLAR_PICKAXE, new String[]{"SNS", "DBD", "SDS"},
                'S', shard, 'N', new RecipeChoice.MaterialChoice(Material.NETHERITE_INGOT), 'D', new RecipeChoice.MaterialChoice(Material.DIAMOND_BLOCK),
                'B', RecipeChoice.exactChoice(ItemStack.of(Material.NETHERITE_PICKAXE)));
        // Early-mid game on purpose: the Starter Journey asks for one and walls need it; levels carry the real cost.
        // exactChoice: a Fortress Heart is a lodestone too and must not be used up as one.
        star(plugin, items, FORTRESS_HEART, new String[]{"DOD", "GLG", "DOD"},
                'D', new RecipeChoice.MaterialChoice(Material.DIAMOND), 'O', new RecipeChoice.MaterialChoice(Material.OBSIDIAN),
                'G', new RecipeChoice.MaterialChoice(Material.GOLD_BLOCK), 'L', RecipeChoice.exactChoice(ItemStack.of(Material.LODESTONE)));
        star(plugin, items, ASTRAL_BLADE, new String[]{"SNS", "EBE", "SES"},
                'S', shard, 'N', new RecipeChoice.MaterialChoice(Material.NETHERITE_INGOT), 'E', new RecipeChoice.MaterialChoice(Material.ECHO_SHARD),
                'B', RecipeChoice.exactChoice(ItemStack.of(Material.NETHERITE_SWORD)));
    }

    /**
     * Tier recipes accept any item of the base material; this checks it is really the tier below (by tag, so old lore
     * still works) and carries a pickaxe's enchantments and wear over to the upgrade.
     */
    public static Listener tierCheck(Items items) {
        return new Listener() {
            @EventHandler
            public void onPrepare(PrepareItemCraftEvent event) {
                ItemStack result = event.getInventory().getResult();
                CustomItem type = items.of(result);
                int tier = items.tier(result);
                if (type == null || tier <= 1) {
                    return;
                }
                ItemStack base = null;
                for (ItemStack stack : event.getInventory().getMatrix()) {
                    if (stack != null && stack.getType() == type.material()) {
                        if (items.of(stack) != type || items.tier(stack) != tier - 1) {
                            event.getInventory().setResult(null);
                            return;
                        }
                        base = stack;
                    }
                }
                if (base != null && type.material().getMaxStackSize() == 1) {
                    ItemStack upgraded = result.clone();
                    upgraded.addUnsafeEnchantments(base.getEnchantments());
                    if (base.getItemMeta() instanceof Damageable worn) {
                        upgraded.editMeta(Damageable.class, meta -> meta.setDamage(worn.getDamage()));
                    }
                    event.getInventory().setResult(upgraded);
                }
            }
        };
    }

    private static void tier(Plugin plugin, Items items, CustomItem type, int tier, int amount, String[] shape, Object... ingredients) {
        ShapedRecipe recipe = new ShapedRecipe(new NamespacedKey(plugin, type.id() + "_" + tier), items.create(type, amount, tier));
        recipe.shape(shape);
        for (int i = 0; i < ingredients.length; i += 2) {
            recipe.setIngredient((Character) ingredients[i], (RecipeChoice) ingredients[i + 1]);
        }
        plugin.getServer().addRecipe(recipe);
    }

    private static void star(Plugin plugin, Items items, CustomItem type, String[] shape, Object... ingredients) {
        ShapedRecipe recipe = new ShapedRecipe(new NamespacedKey(plugin, type.id()), items.create(type, 1));
        recipe.shape(shape);
        for (int i = 0; i < ingredients.length; i += 2) {
            recipe.setIngredient((Character) ingredients[i], (RecipeChoice) ingredients[i + 1]);
        }
        plugin.getServer().addRecipe(recipe);
    }

    /**
     * Full 3x3: core on top, the plain vanilla base in the middle, 3 of one catalyst and 4 of another around it.
     * exactChoice stops custom/enchanted items being used up as the base.
     */
    private static void upgrade(Plugin plugin, Items items, CustomItem type, Material core, Material sides, Material corners) {
        ShapedRecipe recipe = new ShapedRecipe(new NamespacedKey(plugin, type.id()), items.create(type, 1));
        recipe.shape("RNR", "ABA", "RAR");
        recipe.setIngredient('N', core);
        recipe.setIngredient('A', sides);
        recipe.setIngredient('R', corners);
        recipe.setIngredient('B', RecipeChoice.exactChoice(ItemStack.of(type.material())));
        plugin.getServer().addRecipe(recipe);
    }

    private static void shaped(Plugin plugin, Items items, CustomItem type, int amount, String[] shape, Object... ingredients) {
        ShapedRecipe recipe = new ShapedRecipe(new NamespacedKey(plugin, type.id()), items.create(type, amount));
        recipe.shape(shape);
        for (int i = 0; i < ingredients.length; i += 2) {
            recipe.setIngredient((Character) ingredients[i], (Material) ingredients[i + 1]);
        }
        plugin.getServer().addRecipe(recipe);
    }
}
