package io.github.andrew_pavlov_ua.fortfall.store;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.cases.Cases;
import io.github.andrew_pavlov_ua.fortfall.menus.MainMenu;
import io.github.andrew_pavlov_ua.fortfall.menus.Menu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * /store: FORTFALL's own window for the webstore, showing the real items players get (rank icons, glowing case keys)
 * with prices from {@code store.prices} (and {@code ranks.<group>.store-price}), perks and live odds. Clicking a
 * package sends the store link; the web store (store.provider: CraftingStore or Tebex) does the payment and delivery. A package with no price is hidden.
 */
public final class StoreMenu {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private StoreMenu() {}

    public static void open(FortfallPlugin plugin, Player player) {
        Menu menu = new Menu(54, MM.deserialize("<dark_gray>FORTFALL Store"));
        String url = plugin.getConfig().getString("store.url", "");

        menu.set(4, Menu.item(Material.NETHER_STAR, "<gradient:#55ffff:#ff55ff><b>Support FORTFALL</b></gradient>",
                "Every purchase keeps the server running", "and fills the community goal:", plugin.supporters().goalLine(),
                "At 100%: a Cosmetic Key for everyone online", "", "Delivered automatically, even offline.",
                "Use your exact in-game name at checkout."), p -> {});

        // Ranks: straight from the rank list (name, icon, perks, store price).
        ConfigurationSection ranks = plugin.getConfig().getConfigurationSection("ranks");
        if (ranks != null) {
            int slot = 10;
            String top = highest(List.copyOf(ranks.getKeys(false)), g -> player.hasPermission("group." + g));
            String topName = top == null ? "" : MM.stripTags(ranks.getString(top + ".name", top));
            for (String group : ranks.getKeys(false)) {
                ConfigurationSection rank = Objects.requireNonNull(ranks.getConfigurationSection(group));
                String price = price(plugin, "ranks." + group + ".store-price");
                if (price.isEmpty() || slot > 16) {
                    continue;
                }
                boolean owned = player.hasPermission("group." + group);
                List<String> lore = new ArrayList<>(rank.getStringList("perks").stream().map(perk -> "• " + perk).toList());
                lore.add("");
                lore.add(!owned ? "Price: <gold>" + price : group.equals(top) ? "<green>✔ You own this rank" : "<green>✔ Included in your " + topName + " rank");
                if (!owned) {
                    lore.add("<yellow>Click to buy");
                }
                Material icon = Objects.requireNonNullElse(Material.matchMaterial(rank.getString("icon", "PAPER")), Material.PAPER);
                ItemStack item = Menu.item(icon, rank.getString("name", group), lore.toArray(String[]::new));
                item.editMeta(meta -> meta.setEnchantmentGlintOverride(owned));
                String name = MM.stripTags(rank.getString("name", group));
                String link = link(plugin, "ranks." + group + ".store-link", url);
                menu.set(slot++, item, owned ? p -> alreadyOwned(p, group.equals(top) ? "You're already " + topName + "." : "Your " + topName + " rank already includes " + name + ".")
                        : p -> buy(p, link, name, price));
            }
        }

        // Rank keys and case keys: the real key items, with the odds from the cases.
        key(plugin, menu, 20, Cases.Type.BRONZE_RANK, 1, "bronze_rank", url);
        key(plugin, menu, 22, Cases.Type.SILVER_RANK, 1, "silver_rank", url);
        key(plugin, menu, 24, Cases.Type.GOLD_RANK, 1, "gold_rank", url);
        key(plugin, menu, 28, Cases.Type.COSMETIC, 1, "cosmetic", url);
        key(plugin, menu, 29, Cases.Type.COSMETIC, 5, "cosmetic-5", url);
        key(plugin, menu, 30, Cases.Type.COSMETIC, 10, "cosmetic-10", url);
        key(plugin, menu, 32, Cases.Type.TREASURE, 1, "treasure", url);
        key(plugin, menu, 33, Cases.Type.TREASURE, 5, "treasure-5", url);
        key(plugin, menu, 34, Cases.Type.TREASURE, 10, "treasure-10", url);
        key(plugin, menu, 37, Cases.Type.RAIDER, 1, "raider", url);
        key(plugin, menu, 38, Cases.Type.RAIDER, 5, "raider-5", url);
        key(plugin, menu, 39, Cases.Type.RAIDER, 10, "raider-10", url);

        String starter = price(plugin, "store.prices.starter-pack");
        if (!starter.isEmpty()) {
            ItemStack pack = Menu.item(Material.CHEST, "<gold><b>Starter Pack", "• <green>VIP</green> rank (permanent)",
                    "• 3 Treasure Keys", "• 3 Cosmetic Keys", "", "The best way to begin.", "Price: <gold>" + starter, "<yellow>Click to buy");
            pack.editMeta(meta -> meta.setEnchantmentGlintOverride(true));
            String link = link(plugin, "store.links.starter-pack", url);
            menu.set(42, pack, p -> buy(p, link, "Starter Pack", starter));
        }

        menu.set(49, Menu.item(Material.OAK_SIGN, "<aqua><b>Open the web store", url.isEmpty() ? "Not open yet" : url, "", "<yellow>Click for the link"),
                p -> buy(p, url, "the store", ""));
        menu.back(p -> MainMenu.open(plugin, p));
        player.openInventory(menu.getInventory());
    }

    private static void key(FortfallPlugin plugin, Menu menu, int slot, Cases.Type type, int amount, String priceKey, String url) {
        String price = price(plugin, "store.prices." + priceKey);
        if (price.isEmpty()) {
            return;
        }
        ItemStack item = plugin.cases().key(type, Math.max(1, amount), null);
        String title = (amount > 1 ? amount + "× " : "") + type.display().replace("Case", "Key" + (amount > 1 ? "s" : ""));
        List<Component> lore = new ArrayList<>();
        lore.add(MM.deserialize("<!i><gray>" + (type.rank() ? "One permanent rank. Bound to you." : "Open at spawn or with /cases. Tradeable.")));
        lore.add(Component.empty());
        plugin.cases().odds(type).forEach(line -> lore.add(MM.deserialize("<!i>" + line)));
        lore.add(Component.empty());
        if (type.rank()) {
            lore.add(MM.deserialize("<!i><gray>A rank you already have pays Treasure Keys."));
        }
        lore.add(MM.deserialize("<!i><gray>Price: <gold>" + price));
        lore.add(MM.deserialize("<!i><yellow>Click to buy"));
        item.editMeta(meta -> {
            meta.displayName(MM.deserialize("<!i>" + title));
            meta.lore(lore);
        });
        String name = MM.stripTags(title);
        String link = link(plugin, "store.links." + priceKey, url);
        menu.set(slot, item, p -> buy(p, link, name, price));
    }

    /** A price, or "" if not sold. No default argument: getString(path, def) would skip the plugin's built-in defaults. */
    private static String price(FortfallPlugin plugin, String path) {
        return Objects.requireNonNullElse(plugin.getConfig().getString(path), "");
    }

    /** The package's own store page if one is set (its "More info" address), else the store's front page. */
    private static String link(FortfallPlugin plugin, String path, String fallback) {
        String link = plugin.getConfig().getString(storePath(plugin.getConfig().getString("store.provider", "craftingstore"), path));
        return link == null || !link.startsWith("http") ? fallback : link;
    }

    /** store.provider: tebex reads every package link from store.tebex.links (rank packages by group name) instead. */
    static String storePath(String provider, String path) {
        if (!provider.equalsIgnoreCase("tebex")) {
            return path;
        }
        String key = path.startsWith("store.links.") ? path.substring("store.links.".length())
                : path.startsWith("ranks.") && path.endsWith(".store-link") ? path.substring("ranks.".length(), path.length() - ".store-link".length()) : null;
        return key == null ? path : "store.tebex.links." + key;
    }

    /** The last of {@code groups} (ordered lowest to highest, as in config) the player has, or null. Ranks inherit the ones below. */
    static String highest(List<String> groups, Predicate<String> has) {
        String top = null;
        for (String group : groups) {
            if (has.test(group)) {
                top = group;
            }
        }
        return top;
    }

    private static void alreadyOwned(Player player, String message) {
        player.closeInventory();
        player.sendMessage(MM.deserialize("<red>" + message + " <gray>Pick a higher rank to upgrade; you only pay the difference."));
        player.playSound(player, Sound.ENTITY_VILLAGER_NO, 1f, 1f);
    }

    /** The web store (CraftingStore or Tebex) takes the payment: send the link, with the name to use at checkout. */
    private static void buy(Player player, String url, String what, String price) {
        player.closeInventory();
        if (url.isEmpty()) {
            player.sendMessage(MM.deserialize("<gray>The store isn't open yet."));
            return;
        }
        player.sendMessage(MM.deserialize("<gold>🛒 " + (price.isEmpty() ? "FORTFALL store" : what + " <gray>(" + price + ")</gray>")
                + ": <click:open_url:'" + url + "'><u><aqua>" + url + "</aqua></u></click>"));
        player.sendMessage(MM.deserialize("<gray>At checkout use your exact name: <white>" + player.getName()
                + "</white>. It's delivered within a few minutes, even if you're offline."));
        player.playSound(player, Sound.UI_BUTTON_CLICK, 1f, 1.2f);
    }
}
