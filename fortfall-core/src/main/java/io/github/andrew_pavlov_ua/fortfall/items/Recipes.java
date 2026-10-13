package io.github.andrew_pavlov_ua.fortfall.items;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.Plugin;

import static io.github.andrew_pavlov_ua.fortfall.items.CustomItem.*;

public final class Recipes {

    private Recipes() {}

    public static void registerAll(Plugin plugin, Items items) {
        // Raid items: offence needs a netherite scrap per charge, defence is iron-heavy.
        shaped(plugin, items, BREACH_CHARGE, new String[]{"TIT", "INI", "TIT"},
                'T', Material.TNT, 'I', Material.IRON_BLOCK, 'N', Material.NETHERITE_SCRAP);
        shaped(plugin, items, REINFORCED_OBSIDIAN, new String[]{"OIO", "ICI", "OIO"},
                'O', Material.OBSIDIAN, 'I', Material.IRON_BLOCK, 'C', Material.CRYING_OBSIDIAN);
        shaped(plugin, items, CLAIM_ALARM, new String[]{" R ", "GBG", " R "},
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
        star(plugin, items, FORTRESS_HEART, new String[]{"SNS", "KBK", "SNS"},
                'S', shard, 'N', new RecipeChoice.MaterialChoice(Material.NETHER_STAR), 'K', new RecipeChoice.MaterialChoice(Material.NETHERITE_BLOCK),
                'B', new RecipeChoice.MaterialChoice(Material.BEACON));
        star(plugin, items, ASTRAL_BLADE, new String[]{"SNS", "EBE", "SES"},
                'S', shard, 'N', new RecipeChoice.MaterialChoice(Material.NETHERITE_INGOT), 'E', new RecipeChoice.MaterialChoice(Material.ECHO_SHARD),
                'B', RecipeChoice.exactChoice(ItemStack.of(Material.NETHERITE_SWORD)));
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

    private static void shaped(Plugin plugin, Items items, CustomItem type, String[] shape, Object... ingredients) {
        ShapedRecipe recipe = new ShapedRecipe(new NamespacedKey(plugin, type.id()), items.create(type, 1));
        recipe.shape(shape);
        for (int i = 0; i < ingredients.length; i += 2) {
            recipe.setIngredient((Character) ingredients[i], (Material) ingredients[i + 1]);
        }
        plugin.getServer().addRecipe(recipe);
    }
}
