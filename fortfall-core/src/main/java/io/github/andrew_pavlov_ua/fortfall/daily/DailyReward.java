package io.github.andrew_pavlov_ua.fortfall.daily;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

/**
 * /daily: money once a day, more for every day in a row (up to day 7). Claimable again 20h after the last claim,
 * so a player can keep the same time of day; missing more than 48h resets the streak.
 */
public final class DailyReward implements Listener {
    static final long COOLDOWN = 20 * 3_600_000L;
    static final long STREAK_WINDOW = 48 * 3_600_000L;
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final FortfallPlugin plugin;
    private final File file;
    private final YamlConfiguration data;

    public DailyReward(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "daily.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    /** The streak day this claim counts as (1 = first day / streak lost). */
    static int nextStreak(int streak, long last, long now) {
        return last > 0 && now - last <= STREAK_WINDOW ? Math.min(streak + 1, 7) : 1;
    }

    static double reward(int day, double base, double perDay) {
        return base + perDay * (day - 1);
    }

    public long readyIn(UUID player) {
        return Math.max(0, data.getLong(player + ".last") + COOLDOWN - System.currentTimeMillis());
    }

    public void claim(Player player) {
        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();
        long wait = readyIn(id);
        if (wait > 0) {
            player.sendMessage(MM.deserialize("<gray>Your next daily reward is ready in <yellow>" + hours(wait) + "</yellow>."));
            return;
        }
        if (plugin.economy() == null) {
            player.sendMessage(MM.deserialize("<red>Rewards are unavailable right now."));
            return;
        }
        int day = nextStreak(data.getInt(id + ".streak"), data.getLong(id + ".last"), now);
        double amount = reward(day, plugin.getConfig().getDouble("daily.base", 500), plugin.getConfig().getDouble("daily.per-streak-day", 250));
        plugin.hearts().untaxed(() -> plugin.economy().depositPlayer(player, amount)); // a gift, like votes and the Journey
        data.set(id + ".last", now);
        data.set(id + ".streak", day);
        save();
        player.sendMessage(MM.deserialize("<gold><b>🎁 Daily reward:</b></gold> <green>" + plugin.economy().format(amount)
                + "</green> <gray>(day " + day + (day < 7 ? " of 7; come back tomorrow for more)" : ": max streak!)")));
        player.playSound(player, Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.4f);
        plugin.journey().done(player, "daily");
    }

    /** Status line for the /menu button. */
    public String status(UUID player) {
        long wait = readyIn(player);
        int streak = data.getInt(player + ".streak");
        return (wait == 0 ? "<green>Ready to claim!" : "Next in " + hours(wait)) + (streak > 0 ? " · streak " + streak + "/7" : "");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (readyIn(player.getUniqueId()) > 0) {
            return;
        }
        // Remind once they are logged in (AuthMe), checking every 5s for up to 2 minutes.
        int[] tries = {0};
        plugin.getServer().getScheduler().runTaskTimer(plugin, task -> {
            if (!player.isOnline() || ++tries[0] > 24) {
                task.cancel();
            } else if (plugin.isAuthenticated(player)) {
                task.cancel();
                player.sendMessage(MM.deserialize("<gold>🎁 Your daily reward is ready!</gold> "
                        + "<click:run_command:'/daily'><yellow><u>Click to claim</u></yellow></click> <gray>(or /daily)"));
            }
        }, 60L, 100L);
    }

    private static String hours(long millis) {
        long minutes = millis / 60_000;
        return minutes >= 60 ? minutes / 60 + "h " + minutes % 60 + "m" : Math.max(1, minutes) + "m";
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save daily.yml: " + exception.getMessage());
        }
    }
}
