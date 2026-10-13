package io.github.andrew_pavlov_ua.fortfall.menus;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.items.CustomItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** /recipes: every custom item, and on click its 3x3 crafting grid plus where it drops. */
public final class RecipesMenu {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private RecipesMenu() {}

    public static void open(FortfallPlugin plugin, Player player) {
        CustomItem[] types = CustomItem.values();
        Menu menu = new Menu(types.length + 9, MM.deserialize("<dark_gray>FORTFALL Recipes")); // + a row for Back
        for (int slot = 0; slot < types.length; slot++) {
            CustomItem type = types[slot];
            ItemStack icon = plugin.items().create(type, 1);
            icon.editMeta(meta -> {
                List<Component> lore = new ArrayList<>(Objects.requireNonNullElse(meta.lore(), List.of()));
                lore.add(Component.empty());
                drops(plugin, type).forEach(line -> lore.add(MM.deserialize("<!i><gray>" + line)));
                lore.add(MM.deserialize("<!i><yellow>Click to see the recipe"));
                meta.lore(lore);
            });
            menu.set(slot, icon, viewer -> openRecipe(plugin, viewer, type));
        }
        menu.back(viewer -> MainMenu.open(plugin, viewer));
        player.openInventory(menu.getInventory());
    }

    private static void openRecipe(FortfallPlugin plugin, Player player, CustomItem type) {
        Menu menu = new Menu(27, MM.deserialize("<dark_gray>Recipe: ").append(MM.deserialize(type.displayName())));
        if (Bukkit.getRecipe(new NamespacedKey(plugin, type.id())) instanceof ShapedRecipe recipe) {
            String[] shape = recipe.getShape();
            for (int row = 0; row < shape.length; row++) {
                for (int col = 0; col < shape[row].length(); col++) {
                    RecipeChoice choice = recipe.getChoiceMap().get(shape[row].charAt(col));
                    if (choice != null) {
                        menu.set(row * 9 + 1 + col, choice.getItemStack(), viewer -> {});
                    }
                }
            }
        }
        if (Bukkit.getRecipe(new NamespacedKey(plugin, type.id())) == null) {
            menu.set(11, Menu.item(Material.NETHER_STAR, "<light_purple>Not craftable", "Win it in a Starfall (see /menu)"), viewer -> {});
        }
        menu.set(13, named(Material.ARROW, "<gray>Crafting table"), viewer -> {});
        ItemStack result = plugin.items().create(type, 1);
        result.editMeta(meta -> {
            List<Component> lore = new ArrayList<>(Objects.requireNonNullElse(meta.lore(), List.of()));
            lore.add(Component.empty());
            drops(plugin, type).forEach(line -> lore.add(MM.deserialize("<!i><gray>" + line)));
            if (plugin.getConfig().isSet("shop." + type.id())) {
                double price = plugin.getConfig().getDouble("shop." + type.id());
                String shown = plugin.economy() == null ? String.valueOf(price) : plugin.economy().format(price);
                lore.add(MM.deserialize("<!i><gray>Also in <yellow>/shop</yellow> for " + shown));
            }
            meta.lore(lore);
        });
        menu.set(15, result, viewer -> {});
        menu.back(viewer -> open(plugin, viewer));
        player.openInventory(menu.getInventory());
    }

    /** "Drops from Warden (25%)" lines from the drops config. */
    private static List<String> drops(FortfallPlugin plugin, CustomItem type) {
        List<String> lines = new ArrayList<>();
        ConfigurationSection drops = plugin.getConfig().getConfigurationSection("drops");
        if (drops != null) {
            for (String mob : drops.getKeys(false)) {
                double chance = drops.getDouble(mob + "." + type.id());
                if (chance > 0) {
                    String name = mob.toLowerCase(Locale.ROOT).replace('_', ' ');
                    lines.add("Drops from " + name + " (" + (chance * 100 < 1 ? String.format(Locale.ROOT, "%.1f", chance * 100) : String.valueOf(Math.round(chance * 100))) + "%)");
                }
            }
        }
        return lines;
    }

    private static ItemStack named(Material material, String name) {
        ItemStack stack = ItemStack.of(material);
        stack.editMeta(meta -> meta.displayName(MM.deserialize("<!i>" + name)));
        return stack;
    }
}
