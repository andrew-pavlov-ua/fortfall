package io.github.andrew_pavlov_ua.fortfall.season;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.titles.Titles;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Monthly Seasons: the longest Crown reign, most Hearts cracked and most Stars claimed win a permanent title
 * (Monarch, Warlord, Star Lord) and a place in the history. Nothing is reset except the season scores.
 */
public final class Seasons {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final YearMonth FIRST = YearMonth.of(2026, 10);

    /** A competed stat: its winner's title and how to show a score. */
    private enum Category {
        REIGN("reign", Titles.Kind.MONARCH, "Longest Crown reign"),
        HEARTS("hearts", Titles.Kind.WARLORD, "Most Hearts cracked"),
        STARS("stars", Titles.Kind.STAR_LORD, "Most Stars claimed");

        final String stat;
        final Titles.Kind title;
        final String label;

        Category(String stat, Titles.Kind title, String label) {
            this.stat = stat;
            this.title = title;
            this.label = label;
        }

        String format(long score) {
            return this == REIGN ? (score >= 60 ? score / 60 + "h " + score % 60 + "m" : score + "m") : String.valueOf(score);
        }
    }

    private final FortfallPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private boolean dirty;

    public Seasons(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "seasons.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
        if (data.getString("current") == null) {
            data.set("current", YearMonth.now().toString());
            dirty = true;
        }
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 600L, 1200L);
    }

    /** Season 1 is October 2026. */
    static int number(YearMonth month) {
        return (int) (FIRST.until(month, java.time.temporal.ChronoUnit.MONTHS) + 1);
    }

    /** Highest positive score, or null. */
    static @Nullable Map.Entry<UUID, Long> best(Map<UUID, Long> scores) {
        return scores.entrySet().stream().filter(e -> e.getValue() > 0).max(Map.Entry.comparingByValue()).orElse(null);
    }

    /** Called for every counted stat (Titles) and each minute of Crown reign; only competed stats are kept. */
    public void add(UUID player, String stat, long amount) {
        for (Category category : Category.values()) {
            if (category.stat.equals(stat)) {
                String path = "scores." + stat + "." + player;
                data.set(path, data.getLong(path) + amount);
                dirty = true;
            }
        }
    }

    private void tick() {
        if (!YearMonth.now().toString().equals(data.getString("current"))) {
            end();
        }
        if (dirty) {
            save();
        }
    }

    /** Ends the current season now: crowns the winners, keeps them in the history, starts the next one. */
    public String end() {
        YearMonth season = YearMonth.parse(data.getString("current", YearMonth.now().toString()));
        List<String> winners = new ArrayList<>();
        for (Category category : Category.values()) {
            Map.Entry<UUID, Long> best = best(scores(category));
            if (best == null) {
                continue;
            }
            String name = Bukkit.getOfflinePlayer(best.getKey()).getName();
            plugin.titles().award(best.getKey(), category.title);
            winners.add(category.title.display + "</b> <white>" + name + "</white> <gray>(" + category.label.toLowerCase() + ": " + category.format(best.getValue()) + ")");
        }
        String header = "<gold><b>🏆 Season " + number(season) + " is over!";
        Bukkit.broadcast(MM.deserialize(header));
        winners.forEach(line -> Bukkit.broadcast(MM.deserialize("  <b>" + line)));
        if (winners.isEmpty()) {
            Bukkit.broadcast(MM.deserialize("  <gray>Nobody scored this time."));
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(player, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        }
        List<String> history = new ArrayList<>(data.getStringList("history"));
        history.addFirst("Season " + number(season) + ": " + (winners.isEmpty() ? "no winners" : String.join(" · ", winners)));
        data.set("history", history);
        data.set("scores", null);
        YearMonth next = YearMonth.now().equals(season) ? season.plusMonths(1) : YearMonth.now();
        data.set("current", next.toString());
        save();
        return "Season " + number(season) + " ended; " + winners.size() + " winner(s). Season " + number(next) + " started.";
    }

    private Map<UUID, Long> scores(Category category) {
        Map<UUID, Long> scores = new HashMap<>();
        ConfigurationSection section = data.getConfigurationSection("scores." + category.stat);
        if (section != null) {
            section.getKeys(false).forEach(id -> scores.put(UUID.fromString(id), section.getLong(id)));
        }
        return scores;
    }

    /** Lore lines for /menu: current leaders, time left, last season's winners. */
    public List<String> summary() {
        YearMonth season = YearMonth.parse(data.getString("current", YearMonth.now().toString()));
        long days = Duration.between(LocalDateTime.now(), season.plusMonths(1).atDay(1).atStartOfDay()).toDays();
        List<String> lines = new ArrayList<>();
        lines.add("Season " + number(season) + " ends in " + Math.max(0, days) + " day(s)");
        lines.add("");
        for (Category category : Category.values()) {
            Map.Entry<UUID, Long> best = best(scores(category));
            lines.add(category.title.display + "<gray>: " + category.label.toLowerCase());
            lines.add(best == null ? "  <dark_gray>nobody yet" : "  <white>" + Bukkit.getOfflinePlayer(best.getKey()).getName()
                    + " <gray>(" + category.format(best.getValue()) + ")");
        }
        List<String> history = data.getStringList("history");
        if (!history.isEmpty()) {
            lines.add("");
            lines.add("<gray>Last: " + MM.stripTags(history.getFirst()));
        }
        lines.add("");
        lines.add("Winners keep their title forever");
        return lines;
    }

    private void save() {
        try {
            data.save(file);
            dirty = false;
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save seasons.yml: " + exception.getMessage());
        }
    }
}
