package io.github.andrew_pavlov_ua.fortfall.menus;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.items.CustomItem;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import static io.github.andrew_pavlov_ua.fortfall.menus.Menu.item;

/** /fortfall events (and /menu for admins): try out server events and get test items without typing commands. */
public final class AdminMenu {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private AdminMenu() {}

    public static void open(FortfallPlugin plugin, Player player) {
        Menu menu = new Menu(27, MM.deserialize("<dark_red>Admin: test events"));
        menu.set(4, item(Material.NETHER_STAR, "<light_purple><b>Starfall status", plugin.starfall().status()), p -> {});
        menu.set(10, item(Material.BEACON, "<light_purple><b>Starfall near me", "Lands 25-50 blocks away in 10s,", "with guards. Win it to test the loot."),
                p -> say(p, plugin.starfall().start(10, p.getLocation())));
        menu.set(11, item(Material.FIRE_CHARGE, "<light_purple><b>Starfall (real)", "Random wild spot, normal 5-minute", "warning to the whole server"),
                p -> say(p, plugin.starfall().start(plugin.getConfig().getInt("starfall.warning-minutes", 5) * 60)));
        menu.set(12, item(Material.BARRIER, "<red><b>Stop Starfall", "Removes the beacon and guards"), p -> {
            plugin.starfall().stop();
            say(p, "Starfall stopped.");
        });
        menu.set(14, item(Material.NETHER_STAR, "<light_purple>Give me 8 Star Shards"), p -> give(plugin, p, plugin.items().create(CustomItem.STAR_SHARD, 8)));
        menu.set(15, item(Material.LODESTONE, "<gold>Give me a Fortress Heart"), p -> give(plugin, p, plugin.hearts().heartItem(1)));
        menu.set(16, item(Material.SUNFLOWER, "<yellow>Give me $100,000"), p -> {
            p.closeInventory();
            plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), "eco give " + p.getName() + " 100000");
        });
        menu.set(13, item(Material.GOLDEN_HELMET, "<gold><b>Announce the King", "Broadcasts the Crown holder and the", "area of their Heart now, like the", "regular Crown hunt hint"),
                p -> say(p, plugin.crown().announceNow()));
        menu.set(21, item(Material.CRYING_OBSIDIAN, "<dark_purple>Give me tier V wall gear", "16 Reinforced Obsidian V", "+ a Mason's Pickaxe V"), p -> {
            give(plugin, p, plugin.items().create(CustomItem.REINFORCED_OBSIDIAN, 16, 5));
            give(plugin, p, plugin.items().create(CustomItem.SIEGE_PICKAXE, 1, 5));
        });
        menu.set(20, item(Material.CHEST, "<aqua>Give me every custom item", "One of each, for testing"), p -> {
            for (CustomItem type : CustomItem.values()) {
                give(plugin, p, type == CustomItem.FORTRESS_HEART ? plugin.hearts().heartItem(1) : plugin.items().create(type, 1));
            }
        });
        menu.set(22, item(Material.WRITABLE_BOOK, "<green>Make a backup now", "Zips world + plugin data"), p -> {
            p.closeInventory();
            say(p, plugin.backups().run(p) ? "Backup started..." : "A backup is already running.");
        });
        menu.set(23, item(Material.REINFORCED_DEEPSLATE, "<dark_purple><b>Build a showcase base", "A sealed fortress " + io.github.andrew_pavlov_ua.fortfall.raid.ShowcaseBase.COVER + " blocks under you,",
                "owned by you: tier V double walls, water,", "Heart V vault, alarms, decoy, signs.", "<red>Replaces the ground there. Asks first."),
                p -> MainMenu.confirm(plugin, p, "Build the showcase base here?",
                        q -> q.sendMessage(MM.deserialize(io.github.andrew_pavlov_ua.fortfall.raid.ShowcaseBase.build(plugin, q))), q -> open(plugin, q)));
        menu.set(25, item(Material.BLUE_BANNER, "<aqua><b>Moderate clans", "Rename a clan, change its tag,", "or delete it (the founder gets", "the creation money back)"),
                p -> plugin.clans().moderate(p));
        menu.set(24, item(Material.CLOCK, "<gray>Reload FORTFALL config"), p -> {
            plugin.reloadConfig();
            say(p, "FORTFALL config reloaded.");
        });
        menu.set(18, item(Material.RED_BANNER, "<red><b>Rebuild the capital", "Rebuilds the spawn island in its own world",
                "from scratch, resets /spawn and its admin claim.", "Lags the server for a few seconds.", "<red>Asks to confirm first"),
                p -> MainMenu.confirm(plugin, p, "Rebuild the capital?", q -> say(q, plugin.citadel().build()), q -> open(plugin, q)));
        menu.back(p -> MainMenu.open(plugin, p));
        player.openInventory(menu.getInventory());
    }

    private static void give(FortfallPlugin plugin, Player player, ItemStack stack) {
        player.getInventory().addItem(stack).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
    }

    private static void say(Player player, String message) {
        player.closeInventory();
        player.sendMessage(MM.deserialize("<dark_red>[Admin]</dark_red> <gray>" + message));
    }
}
