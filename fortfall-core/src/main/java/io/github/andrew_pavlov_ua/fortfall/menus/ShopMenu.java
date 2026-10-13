package io.github.andrew_pavlov_ua.fortfall.menus;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.items.CustomItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class ShopMenu {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private ShopMenu() {}

    public static void open(FortfallPlugin plugin, Player player) {
        Economy economy = plugin.economy();
        ConfigurationSection prices = plugin.getConfig().getConfigurationSection("shop");
        if (economy == null || prices == null) {
            player.sendMessage(MM.deserialize("<red>The shop is unavailable right now."));
            return;
        }
        List<String> ids = prices.getKeys(false).stream().filter(id -> CustomItem.fromId(id) != null).toList();
        ConfigurationSection spawnerPrices = plugin.getConfig().getConfigurationSection("spawners");
        List<String> mobs = spawnerPrices == null || plugin.getServer().getPluginManager().getPlugin("SmartSpawner") == null
                ? List.of() : List.copyOf(spawnerPrices.getKeys(false));
        int spawnerRow = (ids.size() + 8) / 9 * 9; // spawners start on their own row
        int effectRow = spawnerRow + (mobs.size() + 8) / 9 * 9; // then kill effects (VIP and up)
        var effects = io.github.andrew_pavlov_ua.fortfall.cosmetics.KillEffects.Effect.values();
        Menu menu = new Menu(effectRow + effects.length + 9, MM.deserialize("<dark_gray>FORTFALL Shop")); // + a row for Back
        for (int slot = 0; slot < ids.size() && slot < 54; slot++) {
            CustomItem type = Objects.requireNonNull(CustomItem.fromId(ids.get(slot)));
            double price = prices.getDouble(ids.get(slot));
            menu.set(slot, priced(plugin.items().create(type, 1), economy, price),
                    buyer -> buy(economy, buyer, type.displayName(), price, () -> give(buyer, plugin.items().create(type, 1))));
        }
        for (int i = 0; i < mobs.size() && spawnerRow + i < 54; i++) {
            String mob = mobs.get(i);
            double price = spawnerPrices.getDouble(mob);
            String name = "<gold>" + Character.toUpperCase(mob.charAt(0)) + mob.substring(1).replace('_', ' ') + " Spawner";
            ItemStack icon = ItemStack.of(Material.SPAWNER);
            icon.editMeta(meta -> {
                meta.displayName(MM.deserialize("<!i>" + name));
                meta.lore(List.of(MM.deserialize("<!i><gray>Generates loot and XP without mobs.")));
            });
            // SmartSpawner makes the real spawner item (stackable, with its GUI).
            menu.set(spawnerRow + i, priced(icon, economy, price), buyer -> buy(economy, buyer, name, price,
                    () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "smartspawner give " + buyer.getName() + " " + mob + " 1")));
        }
        for (int i = 0; i < effects.length && effectRow + i < 45; i++) {
            var effect = effects[i];
            menu.set(effectRow + i, plugin.killEffects().shopIcon(player, effect), buyer -> {
                plugin.killEffects().buy(buyer, effect);
                open(plugin, buyer);
            });
        }
        menu.back(p -> MainMenu.open(plugin, p));
        player.openInventory(menu.getInventory());
    }

    private static ItemStack priced(ItemStack icon, Economy economy, double price) {
        icon.editMeta(meta -> {
            List<Component> lore = new ArrayList<>(Objects.requireNonNullElse(meta.lore(), List.of()));
            lore.add(Component.empty());
            lore.add(MM.deserialize("<!i><gray>Price: <green>" + economy.format(price)));
            lore.add(MM.deserialize("<!i><yellow>Click to buy"));
            meta.lore(lore);
        });
        return icon;
    }

    private static void give(Player player, ItemStack item) {
        player.getInventory().addItem(item).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
    }

    private static void buy(Economy economy, Player player, String name, double price, Runnable deliver) {
        if (!economy.has(player, price) || !economy.withdrawPlayer(player, price).transactionSuccess()) {
            player.sendMessage(MM.deserialize("<red>You need " + economy.format(price) + ". Earn money with /sell, /ah and /order."));
            player.playSound(player, Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }
        deliver.run();
        player.sendMessage(MM.deserialize("<green>Bought </green>" + name + "<green> for " + economy.format(price) + "."));
        player.playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
    }
}
