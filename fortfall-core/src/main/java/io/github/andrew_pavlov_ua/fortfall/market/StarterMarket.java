package io.github.andrew_pavlov_ua.fortfall.market;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.TreeMap;

/**
 * The Starter Market: vanilla blocks and food in /shop while the server is small and the AH is empty. It closes for
 * good once the 7-day average of the daily peak online reaches starter-market.close-at-players, after a few days'
 * warning. Daily peaks are kept in starter-market.yml.
 */
public final class StarterMarket implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    static final int DAYS = 7;
    static final int MIN_DAYS = 3; // don't judge on a single busy launch day

    private final FortfallPlugin plugin;
    private final File file;
    private final YamlConfiguration data;

    public StarterMarket(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "starter-market.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::check, 1200L, 72_000L);
    }

    public boolean open() {
        long closeAt = data.getLong("close-at");
        return closeAt == 0 || System.currentTimeMillis() < closeAt;
    }

    /** One line for the shop: how long it stays, or when it closes. */
    public String status() {
        long closeAt = data.getLong("close-at");
        int goal = plugin.getConfig().getInt("starter-market.close-at-players", 15);
        if (closeAt == 0) {
            return "Open until the server averages " + goal + " players at its daily peak.";
        }
        long hours = Math.max(0, (closeAt - System.currentTimeMillis()) / 3_600_000L);
        return "<red>Closing in " + (hours >= 24 ? hours / 24 + " days" : hours + " hours") + ": the player economy takes over.";
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        String today = "peaks." + today();
        int online = plugin.getServer().getOnlinePlayers().size();
        if (online > data.getInt(today)) {
            data.set(today, online);
            save();
        }
        if (data.getLong("close-at") > 0 && open()) {
            event.getPlayer().sendMessage(MM.deserialize("<gold>Starter Market:</gold> <gray>" + MM.stripTags(status())));
        }
    }

    /** Starts the countdown once the server is big enough. */
    private void check() {
        if (data.getLong("close-at") != 0) {
            return;
        }
        Map<LocalDate, Integer> peaks = new TreeMap<>();
        var section = data.getConfigurationSection("peaks");
        if (section != null) {
            section.getKeys(false).forEach(day -> peaks.put(LocalDate.parse(day), section.getInt(day)));
        }
        if (shouldClose(peaks, LocalDate.now(ZoneId.systemDefault()), plugin.getConfig().getInt("starter-market.close-at-players", 15))) {
            int days = plugin.getConfig().getInt("starter-market.warning-days", 3);
            data.set("close-at", System.currentTimeMillis() + days * 86_400_000L);
            save();
            plugin.getServer().broadcast(MM.deserialize("<gold><b>Starter Market</b></gold> <gray>The server has grown! The Starter Market in /shop closes in "
                    + days + " days: from then on, blocks and food come from players on /ah and /order."));
        }
    }

    /** Average of the recorded daily peaks over the last DAYS days, once at least MIN_DAYS are recorded. */
    static boolean shouldClose(Map<LocalDate, Integer> peaks, LocalDate today, int goal) {
        var recent = peaks.entrySet().stream().filter(e -> !e.getKey().isAfter(today) && e.getKey().isAfter(today.minusDays(DAYS)))
                .mapToInt(Map.Entry::getValue).toArray();
        return recent.length >= MIN_DAYS && java.util.Arrays.stream(recent).average().orElse(0) >= goal;
    }

    private static String today() {
        return LocalDate.now(ZoneId.systemDefault()).toString();
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save starter-market.yml: " + exception.getMessage());
        }
    }
}
