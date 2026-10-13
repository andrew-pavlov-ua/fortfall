package io.github.andrew_pavlov_ua.fortfall.vote;

import com.vexsoftware.votifier.model.Vote;
import com.vexsoftware.votifier.model.VotifierEvent;
import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.cases.Cases;
import io.github.andrew_pavlov_ua.fortfall.menus.MainMenu;
import io.github.andrew_pavlov_ua.fortfall.menus.Menu;
import io.github.andrew_pavlov_ua.fortfall.titles.Titles;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Vote rewards (NuVotifier): server lists tell us who voted. Balanced against the economy: a vote pays like a slice
 * of /daily, keys only come from streaks and the monthly top 3, and the server-wide vote party pays cosmetics only.
 * Settings in {@code vote:}; per-player progress in votes.yml.
 */
public final class Votes implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final Pattern NAME = Pattern.compile("\\.?[A-Za-z0-9_]{1,16}"); // "." = Bedrock (Floodgate)
    private static final long SAME_SITE_MILLIS = 20 * 3_600_000L; // lists allow one vote a day; never pay twice in 20h

    private final FortfallPlugin plugin;
    private final File file;
    private final YamlConfiguration data;

    public Votes(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "votes.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::monthCheck, 1200L, 12000L);
    }

    @EventHandler
    public void onVote(VotifierEvent event) {
        Vote vote = event.getVote();
        if (Bukkit.isPrimaryThread()) {
            handle(vote.getUsername(), vote.getServiceName());
        } else {
            Bukkit.getScheduler().runTask(plugin, () -> handle(vote.getUsername(), vote.getServiceName()));
        }
    }

    /** One vote: pays the vote, the all-sites bonus and streak keys, and moves the vote party along. */
    void handle(String name, String service) {
        if (name == null || !NAME.matcher(name).matches()) {
            return;
        }
        OfflinePlayer player = Bukkit.getOfflinePlayerIfCached(name);
        if (player == null || !player.hasPlayedBefore() && !player.isOnline()) {
            plugin.getLogger().info("Vote from " + service + " for " + name + " ignored: that player never joined.");
            return;
        }
        String base = "players." + player.getUniqueId();
        long now = System.currentTimeMillis();
        plugin.getLogger().info("Vote from " + service + " for " + name); // the exact service name, for vote.sites
        String siteKey = base + ".last." + key(service);
        if (now - data.getLong(siteKey) < SAME_SITE_MILLIS) {
            return; // the same site again within a day
        }
        data.set(siteKey, now);
        data.set(base + ".name", player.getName());
        data.set(base + ".total", data.getInt(base + ".total") + 1);
        monthCheck();
        data.set(base + ".month-votes", data.getInt(base + ".month-votes") + 1);

        String today = LocalDate.now().toString();
        if (!today.equals(data.getString(base + ".day"))) {
            data.set(base + ".day", today);
            data.set(base + ".day-count", 0);
        }
        int sitesToday = data.getInt(base + ".day-count") + 1;
        data.set(base + ".day-count", sitesToday);

        int perVote = plugin.getConfig().getInt("vote.per-vote", 250);
        pay(player, perVote);
        Player online = player.getPlayer();
        tell(online, "<green>🗳 Thanks for voting on " + siteName(service) + "! <white>+$" + String.format("%,d", perVote)
                + "</white> <gray>(" + sitesToday + "/" + Math.max(sitesToday, sites().size()) + " sites today)");
        if (sitesToday == sites().size() && sites().size() > 1) {
            int bonus = plugin.getConfig().getInt("vote.all-sites-bonus", 500);
            pay(player, bonus);
            tell(online, "<gold>🗳 You voted on every site today: <white>+$" + String.format("%,d", bonus) + " bonus</white>!");
        }
        if (sitesToday == plugin.getConfig().getInt("vote.streak-min-sites", 2)) {
            streak(player, base);
        }
        party();
        save();
        Bukkit.broadcast(MM.deserialize("<gray>🗳 " + player.getName() + " voted for the server. <yellow>/vote</yellow> to earn rewards too!"));
    }

    /** A day counts once enough sites were voted on; every 7 days a Treasure Key, every 30 days Raider + Cosmetic keys and "Loyal". */
    private void streak(OfflinePlayer player, String base) {
        LocalDate today = LocalDate.now();
        String last = data.getString(base + ".streak-day");
        int streak = last != null && LocalDate.parse(last).equals(today.minusDays(1)) ? data.getInt(base + ".streak") + 1 : 1;
        data.set(base + ".streak", streak);
        data.set(base + ".streak-day", today.toString());
        Player online = player.getPlayer();
        tell(online, "<aqua>🗳 Vote streak: <white>" + streak + " day" + (streak == 1 ? "" : "s") + "</white>. 7 days: a Treasure Key, 30 days: more.");
        if (streak % 7 == 0) {
            plugin.cases().give(player, Cases.Type.TREASURE, 1);
        }
        if (streak % 30 == 0) {
            plugin.cases().give(player, Cases.Type.RAIDER, 1);
            plugin.cases().give(player, Cases.Type.COSMETIC, 1);
            plugin.titles().award(player.getUniqueId(), Titles.Kind.LOYAL);
        }
    }

    /** Every N votes server-wide: everyone online gets a Cosmetic Key (cosmetics only, so the economy doesn't inflate). */
    private void party() {
        int size = plugin.getConfig().getInt("vote.party-size", 100);
        int count = data.getInt("party") + 1;
        if (count >= size) {
            data.set("party", 0);
            Bukkit.broadcast(MM.deserialize("<light_purple><b>🎉 VOTE PARTY!</b></light_purple> <gray>" + size
                    + " votes reached: everyone online gets a <light_purple>Cosmetic Key</light_purple>!"));
            for (Player player : Bukkit.getOnlinePlayers()) {
                plugin.cases().give(player, Cases.Type.COSMETIC, 1);
                player.playSound(player, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 1f, 1f);
            }
        } else {
            data.set("party", count);
            if (count % Math.max(1, size / 4) == 0) {
                Bukkit.broadcast(MM.deserialize("<light_purple>🎉 Vote party: " + count + "/" + size + " votes. <gray>/vote"));
            }
        }
    }

    /** At the start of a month, the last month's top 3 voters get Treasure keys and the "Top Voter" title. */
    private void monthCheck() {
        String month = YearMonth.now().toString();
        String current = data.getString("month");
        if (month.equals(current)) {
            return;
        }
        data.set("month", month);
        ConfigurationSection players = data.getConfigurationSection("players");
        if (current != null && players != null) {
            List<String> ranking = new ArrayList<>(players.getKeys(false));
            ranking.removeIf(id -> players.getInt(id + ".month-votes") <= 0);
            ranking.sort(Comparator.comparingInt((String id) -> players.getInt(id + ".month-votes")).reversed());
            List<Integer> keys = plugin.getConfig().getIntegerList("vote.monthly-top-keys");
            for (int i = 0; i < Math.min(keys.size(), ranking.size()); i++) {
                OfflinePlayer winner = Bukkit.getOfflinePlayer(UUID.fromString(ranking.get(i)));
                plugin.cases().give(winner, Cases.Type.TREASURE, keys.get(i));
                plugin.titles().award(winner.getUniqueId(), Titles.Kind.TOP_VOTER);
                Bukkit.broadcast(MM.deserialize("<gold>🗳 #" + (i + 1) + " voter of " + current + ": <white>" + winner.getName()
                        + "</white> (" + players.getInt(ranking.get(i) + ".month-votes") + " votes) wins " + keys.get(i) + " Treasure Key" + (keys.get(i) == 1 ? "" : "s") + "!"));
            }
            players.getKeys(false).forEach(id -> players.set(id + ".month-votes", 0));
        }
        save();
    }

    private void pay(OfflinePlayer player, int amount) {
        if (plugin.economy() != null && amount > 0) {
            plugin.hearts().untaxed(() -> plugin.economy().depositPlayer(player, amount)); // a reward, not earnings
        }
    }

    private static void tell(Player player, String message) {
        if (player != null) {
            player.sendMessage(MM.deserialize(message));
            player.playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.4f);
        }
    }

    /** A server list from the config: the service name it sends with votes, a display name, the vote page. */
    record Site(String service, String name, String url) {
        boolean ready() {
            return url.startsWith("http") && !url.contains("XXXX");
        }
    }

    List<Site> sites() {
        List<Site> sites = new ArrayList<>();
        for (Map<?, ?> map : plugin.getConfig().getMapList("vote.sites")) {
            String service = String.valueOf(map.get("service"));
            sites.add(new Site(service, String.valueOf(map.containsKey("name") ? map.get("name") : service), String.valueOf(map.containsKey("url") ? map.get("url") : "")));
        }
        return sites;
    }

    private String siteName(String service) {
        return sites().stream().filter(site -> site.service().equalsIgnoreCase(service)).map(Site::name).findFirst().orElse(service);
    }

    private static String key(String service) {
        return service.replaceAll("[^A-Za-z0-9_-]", "_"); // no dots in YAML paths
    }

    // ---------------------------------------------------------------- /vote

    public void open(Player player) {
        String base = "players." + player.getUniqueId();
        boolean today = LocalDate.now().toString().equals(data.getString(base + ".day"));
        int sitesToday = today ? data.getInt(base + ".day-count") : 0;
        Menu menu = new Menu(36, MM.deserialize("<dark_gray>Vote for FORTFALL"));
        int slot = 10;
        for (Site site : sites()) {
            boolean voted = System.currentTimeMillis() - data.getLong(base + ".last." + key(site.service())) < SAME_SITE_MILLIS;
            boolean ready = site.ready();
            String url = site.url();
            String service = site.service();
            menu.set(slot++, Menu.item(voted ? Material.LIME_DYE : Material.PAPER, (voted ? "<green>✔ " : "<yellow>") + site.name(),
                    voted ? "Voted: come back tomorrow" : ready ? "<yellow>Click: get the vote link in chat" : "<gray>Link not set up yet",
                    "Pays $" + plugin.getConfig().getInt("vote.per-vote", 250) + " per vote"), p -> {
                p.closeInventory();
                p.sendMessage(MM.deserialize(ready ? "<green>🗳 Vote on " + siteName(service) + ": <click:open_url:'" + url + "'><u><aqua>" + url
                        + "</aqua></u></click> <gray>(type your exact in-game name)" : "<gray>This site isn't set up yet."));
            });
            if (slot == 17) {
                break;
            }
        }
        int streak = data.getInt(base + ".streak");
        String streakDay = data.getString(base + ".streak-day");
        boolean alive = streakDay != null && !LocalDate.parse(streakDay).isBefore(LocalDate.now().minusDays(1));
        menu.set(22, Menu.item(Material.CLOCK, "<aqua><b>Your votes", "Today: <white>" + sitesToday + "/" + sites().size() + "</white> sites",
                "Streak: <white>" + (alive ? streak : 0) + " day(s)</white> (2+ sites a day)", "This month: <white>" + data.getInt(base + ".month-votes"),
                "All time: <white>" + data.getInt(base + ".total")), p -> {});
        int size = plugin.getConfig().getInt("vote.party-size", 100);
        menu.set(24, Menu.item(Material.FIREWORK_ROCKET, "<light_purple><b>🎉 Vote party", "<white>" + data.getInt("party") + "/" + size + "</white> votes",
                "When it fills, everyone online", "gets a Cosmetic Key."), p -> {});
        menu.set(20, Menu.item(Material.CHEST, "<gold><b>Rewards", "Each vote: $" + plugin.getConfig().getInt("vote.per-vote", 250),
                "All sites in a day: +$" + plugin.getConfig().getInt("vote.all-sites-bonus", 500), "7-day streak: a Treasure Key",
                "30-day streak: Raider + Cosmetic keys, \"Loyal\"", "Top 3 voters of the month: Treasure keys,", "and the \"Top Voter\" title"), p -> {});
        menu.back(p -> MainMenu.open(plugin, p));
        player.openInventory(menu.getInventory());
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save votes.yml: " + exception.getMessage());
        }
    }
}
