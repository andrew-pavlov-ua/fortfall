package io.github.andrew_pavlov_ua.fortfall.menus;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.crown.Crown;
import io.github.andrew_pavlov_ua.fortfall.heart.FortressHearts;
import io.github.andrew_pavlov_ua.fortfall.titles.Titles;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.UUID;

import static io.github.andrew_pavlov_ua.fortfall.menus.Menu.item;

/** /stats [player] and /menu → Stats: one player's numbers on one screen; look up anyone from the bottom button. */
public final class StatsMenu {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private StatsMenu() {}

    static String kd(int kills, int deaths) {
        return deaths == 0 ? String.valueOf(kills) : String.format(java.util.Locale.ROOT, "%.2f", (double) kills / deaths);
    }

    public static void open(FortfallPlugin plugin, Player viewer, OfflinePlayer target) {
        UUID id = target.getUniqueId();
        int kills = target.getStatistic(Statistic.PLAYER_KILLS);
        int deaths = target.getStatistic(Statistic.DEATHS);
        long hours = target.getStatistic(Statistic.PLAY_ONE_MINUTE) / 20 / 3600; // the stat counts ticks
        String money = plugin.economy() == null ? "?" : plugin.economy().format(plugin.economy().getBalance(target));
        var heart = plugin.hearts().store().of(id);
        double bounty = plugin.bounties().on(id);
        boolean crowned = id.equals(plugin.crown().holder());

        Menu menu = new Menu(27, MM.deserialize("<dark_gray>Stats: " + target.getName()));
        ItemStack head = item(Material.PLAYER_HEAD, (crowned ? "<gold>👑 " : "<white>") + "<b>" + target.getName(),
                target.isOnline() ? "<green>Online" : "<gray>Offline", crowned ? "<gold>Wears the Crown" : "");
        head.editMeta(SkullMeta.class, meta -> meta.setOwningPlayer(target));
        menu.set(4, head, p -> {});
        menu.set(10, item(Material.SUNFLOWER, "<yellow><b>" + money, "Balance"), p -> {});
        menu.set(11, item(Material.IRON_SWORD, "<red><b>PvP", "Kills: <white>" + kills, "Deaths: <white>" + deaths, "K/D: <white>" + kd(kills, deaths)), p -> {});
        menu.set(12, item(Material.CLOCK, "<aqua><b>" + hours + "h played"), p -> {});
        menu.set(13, item(Material.TNT, "<red><b>Hearts cracked", "<white>" + plugin.titles().stat(id, "hearts")), p -> {});
        menu.set(14, item(Material.NETHER_STAR, "<light_purple><b>Stars claimed", "<white>" + plugin.titles().stat(id, "stars")), p -> {});
        menu.set(15, item(Material.NAME_TAG, "<gold><b>Titles", "<white>" + plugin.titles().earnedCount(id) + "</white> of " + Titles.Kind.values().length + " earned"), p -> {});
        menu.set(16, heart == null ? item(Material.LODESTONE, "<gold><b>Fortress Heart", "None placed")
                : item(Material.LODESTONE, "<gold><b>Fortress Heart " + FortressHearts.roman(heart.level),
                String.format("%,d", Crown.power(heart)) + " power"), p -> {});
        menu.set(22, item(Material.WITHER_SKELETON_SKULL, "<dark_red><b>Bounty", bounty > 0 && plugin.economy() != null
                ? "<green>" + plugin.economy().format(bounty) + "</green> on their head" : "None"), p -> {});
        menu.set(26, item(Material.SPYGLASS, "<aqua><b>Look up a player", "Anyone who has played here"),
                p -> TextPrompt.ask(plugin, p, "Look up a player", "Whose stats do you want to see?", "Player name", "", name -> {
                    OfflinePlayer other = Bukkit.getOfflinePlayerIfCached(name);
                    if (other == null) {
                        p.sendMessage(MM.deserialize("<red>Nobody called " + MM.escapeTags(name) + " has played here."));
                    } else {
                        open(plugin, p, other);
                    }
                }));
        menu.back(p -> MainMenu.open(plugin, p));
        viewer.openInventory(menu.getInventory());
    }
}
