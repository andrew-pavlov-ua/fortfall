package io.github.andrew_pavlov_ua.fortfall.menus;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * /ranks: every rank with its perks. Ranks are sold only in the store (real money); clicking one opens the store.
 * They can also be won from rank cases.
 */
public final class RanksMenu {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private RanksMenu() {}

    public static void open(FortfallPlugin plugin, Player player) {
        ConfigurationSection ranks = plugin.getConfig().getConfigurationSection("ranks");
        if (ranks == null) {
            player.sendMessage(MM.deserialize("<red>Ranks are unavailable right now."));
            return;
        }
        List<String> groups = List.copyOf(ranks.getKeys(false));
        Menu menu = new Menu(groups.size() + 9, MM.deserialize("<dark_gray>FORTFALL Ranks")); // + a row for Back
        for (int i = 0; i < groups.size(); i++) {
            String group = groups.get(i);
            ConfigurationSection rank = Objects.requireNonNull(ranks.getConfigurationSection(group));
            boolean has = player.hasPermission("group." + group);
            Material material = Objects.requireNonNullElse(Material.matchMaterial(rank.getString("icon", "PAPER")), Material.PAPER);
            ItemStack icon = ItemStack.of(material);
            icon.editMeta(meta -> {
                meta.displayName(MM.deserialize("<!i>" + rank.getString("name", group)));
                List<Component> lore = new ArrayList<>();
                rank.getStringList("perks").forEach(perk -> lore.add(MM.deserialize("<!i><gray>• " + perk)));
                lore.add(Component.empty());
                if (has) {
                    lore.add(MM.deserialize("<!i><green>✔ You own this rank"));
                } else {
                    lore.add(MM.deserialize("<!i><gray>Store price: <gold>" + rank.getString("store-price", "see /store")));
                    lore.add(MM.deserialize("<!i><gray>Or win it from a rank case (/cases)"));
                    lore.add(MM.deserialize("<!i><yellow>Click to open the store"));
                }
                meta.lore(lore);
                meta.setEnchantmentGlintOverride(has);
            });
            // Few ranks spread out; up to 9 sit centred in the top row.
            int slot = groups.size() <= 4 ? 2 + i * 2 : Math.max(0, (9 - groups.size()) / 2) + i;
            menu.set(slot, icon, p -> {
                p.closeInventory();
                p.performCommand("store");
            });
        }
        menu.back(p -> MainMenu.open(plugin, p));
        player.openInventory(menu.getInventory());
    }
}
