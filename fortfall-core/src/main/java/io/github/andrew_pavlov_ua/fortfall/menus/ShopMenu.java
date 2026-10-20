package io.github.andrew_pavlov_ua.fortfall.menus;

import com.earth2me.essentials.Essentials;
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
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * /shop: a hub. The FORTFALL rows are pinned on top and always there (custom items, spawners, kill effects); below
 * them the Starter Market's vanilla categories, which close once the server is big enough (see StarterMarket).
 */
public final class ShopMenu {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private ShopMenu() {}

    public static void open(FortfallPlugin plugin, Player player) {
        Economy economy = plugin.economy();
        if (economy == null) {
            player.sendMessage(MM.deserialize("<red>The shop is unavailable right now."));
            return;
        }
        Menu menu = new Menu(45, MM.deserialize("<dark_gray>FORTFALL Shop"));
        // Pinned: FORTFALL's own goods.
        menu.set(11, Menu.item(Material.TNT, "<gold><b>★ FORTFALL items", "Raid gear, weapons and armor sets", "<yellow>Click to browse"),
                p -> openCustom(plugin, p));
        menu.set(13, Menu.item(Material.SPAWNER, "<gold><b>★ Spawners", "AFK income: loot and XP without mobs", "<yellow>Click to browse"),
                p -> openSpawners(plugin, p));
        menu.set(15, Menu.item(Material.BLAZE_POWDER, "<gold><b>★ Kill effects", "Show off when you win a fight (VIP+)", "<yellow>Click to browse"),
                p -> openEffects(plugin, p));
        // Starter Market.
        ConfigurationSection categories = plugin.getConfig().getConfigurationSection("starter-market.categories");
        boolean open = plugin.starterMarket().open() && categories != null;
        menu.set(22, Menu.item(open ? Material.EMERALD : Material.BARRIER, open ? "<green><b>Starter Market" : "<gray><b>Starter Market (closed)",
                open ? "Basics from the server while it's small." : "The server has grown: buy blocks and",
                open ? MM.stripTags(plugin.starterMarket().status()) : "food from players on /ah and /order."), p -> {});
        if (open) {
            List<String> keys = List.copyOf(categories.getKeys(false));
            int start = 31 - keys.size() / 2;
            for (int i = 0; i < keys.size() && start + i < 36; i++) {
                ConfigurationSection category = categories.getConfigurationSection(keys.get(i));
                Material icon = Objects.requireNonNullElse(Material.matchMaterial(category.getString("icon", "CHEST")), Material.CHEST);
                menu.set(start + i, Menu.item(icon, category.getString("name", keys.get(i)), "<yellow>Click to browse"),
                        p -> openCategory(plugin, p, category));
            }
        }
        menu.back(p -> MainMenu.open(plugin, p));
        player.openInventory(menu.getInventory());
    }

    private static void openCustom(FortfallPlugin plugin, Player player) {
        Economy economy = plugin.economy();
        ConfigurationSection prices = plugin.getConfig().getConfigurationSection("shop");
        List<String> ids = prices == null ? List.of() : prices.getKeys(false).stream().filter(id -> CustomItem.fromId(id) != null).toList();
        Menu menu = new Menu(ids.size() + 9, MM.deserialize("<dark_gray>Shop: FORTFALL items"));
        for (int slot = 0; slot < ids.size() && slot < 45; slot++) {
            CustomItem type = Objects.requireNonNull(CustomItem.fromId(ids.get(slot)));
            double price = prices.getDouble(ids.get(slot));
            menu.set(slot, priced(plugin.items().create(type, 1), economy, price, 1),
                    buyer -> buy(economy, buyer, type.displayName(), price, () -> give(buyer, plugin.items().create(type, 1))));
        }
        menu.back(p -> open(plugin, p));
        player.openInventory(menu.getInventory());
    }

    private static void openSpawners(FortfallPlugin plugin, Player player) {
        Economy economy = plugin.economy();
        ConfigurationSection spawnerPrices = plugin.getConfig().getConfigurationSection("spawners");
        List<String> mobs = spawnerPrices == null || plugin.getServer().getPluginManager().getPlugin("SmartSpawner") == null
                ? List.of() : List.copyOf(spawnerPrices.getKeys(false));
        Menu menu = new Menu(mobs.size() + 9, MM.deserialize("<dark_gray>Shop: Spawners"));
        for (int i = 0; i < mobs.size() && i < 45; i++) {
            String mob = mobs.get(i);
            double price = spawnerPrices.getDouble(mob);
            String name = "<gold>" + Character.toUpperCase(mob.charAt(0)) + mob.substring(1).replace('_', ' ') + " Spawner";
            ItemStack icon = ItemStack.of(Material.SPAWNER);
            icon.editMeta(meta -> {
                meta.displayName(MM.deserialize("<!i>" + name));
                meta.lore(List.of(MM.deserialize("<!i><gray>Generates loot and XP without mobs.")));
            });
            // SmartSpawner makes the real spawner item (stackable, with its GUI).
            menu.set(i, priced(icon, economy, price, 1), buyer -> buy(economy, buyer, name, price,
                    () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "smartspawner give " + buyer.getName() + " " + mob + " 1")));
        }
        menu.back(p -> open(plugin, p));
        player.openInventory(menu.getInventory());
    }

    private static void openEffects(FortfallPlugin plugin, Player player) {
        var effects = io.github.andrew_pavlov_ua.fortfall.cosmetics.KillEffects.Effect.values();
        Menu menu = new Menu(effects.length + 9, MM.deserialize("<dark_gray>Shop: Kill effects"));
        for (int i = 0; i < effects.length && i < 45; i++) {
            var effect = effects[i];
            menu.set(i, plugin.killEffects().shopIcon(player, effect), buyer -> {
                plugin.killEffects().buy(buyer, effect);
                openEffects(plugin, buyer);
            });
        }
        menu.back(p -> open(plugin, p));
        player.openInventory(menu.getInventory());
    }

    /** One Starter Market category: items: { MATERIAL: [amount, price] }. Shift-click buys 4 at once. */
    private static void openCategory(FortfallPlugin plugin, Player player, ConfigurationSection category) {
        Economy economy = plugin.economy();
        ConfigurationSection items = category.getConfigurationSection("items");
        List<String> keys = items == null ? List.of() : List.copyOf(items.getKeys(false));
        Menu menu = new Menu(keys.size() + 9, MM.deserialize("<dark_gray>Shop: ").append(MM.deserialize(category.getString("name", "Market"))));
        int slot = 0;
        for (String key : keys) {
            Material material = Material.matchMaterial(key);
            List<Integer> entry = items.getIntegerList(key);
            if (material == null || !material.isItem() || entry.size() != 2 || slot >= 45) {
                plugin.getLogger().warning("starter-market: skipped bad entry " + key);
                continue;
            }
            int amount = entry.get(0);
            double price = safePrice(material, amount, entry.get(1), plugin.getConfig().getDouble("starter-market.min-price-times-sell", 3));
            String name = amount + "x " + MM.escapeTags(key.toLowerCase(java.util.Locale.ROOT).replace('_', ' '));
            menu.set(slot++, priced(ItemStack.of(material, Math.min(amount, material.getMaxStackSize())), economy, price, 4), (buyer, click) -> {
                int times = click == ClickType.SHIFT_LEFT || click == ClickType.SHIFT_RIGHT ? 4 : 1;
                if (!plugin.starterMarket().open()) {
                    buyer.sendMessage(MM.deserialize("<red>The Starter Market has closed. Find blocks and food on /ah and /order."));
                    buyer.closeInventory();
                    return;
                }
                buy(economy, buyer, (times > 1 ? times + " × " : "") + name, price * times, () -> give(buyer, ItemStack.of(material, amount * times)));
            });
        }
        menu.back(p -> open(plugin, p));
        player.openInventory(menu.getInventory());
    }

    /** Never below minTimes x what /sell pays for the same items, so buying here and selling back can't make money. */
    private static double safePrice(Material material, int amount, double price, double minTimes) {
        if (!(Bukkit.getPluginManager().getPlugin("Essentials") instanceof Essentials essentials)) {
            return price;
        }
        BigDecimal worth = essentials.getWorth().getPrice(essentials, ItemStack.of(material));
        return worth == null ? price : Math.max(price, Math.ceil(worth.doubleValue() * amount * minTimes));
    }

    private static ItemStack priced(ItemStack icon, Economy economy, double price, int bulk) {
        icon.editMeta(meta -> {
            List<Component> lore = new ArrayList<>(Objects.requireNonNullElse(meta.lore(), List.of()));
            lore.add(Component.empty());
            lore.add(MM.deserialize("<!i><gray>Price: <green>" + economy.format(price)));
            lore.add(MM.deserialize("<!i><yellow>Click to buy" + (bulk > 1 ? "<gray>, shift-click for " + bulk + " (" + economy.format(price * bulk) + ")" : "")));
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
