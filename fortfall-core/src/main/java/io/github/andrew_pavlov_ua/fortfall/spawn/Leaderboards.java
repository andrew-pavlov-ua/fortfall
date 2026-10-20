package io.github.andrew_pavlov_ua.fortfall.spawn;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/** 💰 RICHEST (south-east of the keep), ⚔ TOP PVP (north-east), ⚔ TOP CLANS (north-west) and 🏆 SEASON (above the welcome board); refreshed every 5 minutes. */
final class Leaderboards {

    private Leaderboards() {}

    static void update(FortfallPlugin plugin, Citadel citadel) {
        // Players seen in the last 30 days: offline stats are read from disk on the main thread, so the scan stays small.
        long since = System.currentTimeMillis() - 30L * 24 * 3600 * 1000;
        List<OfflinePlayer> players = Arrays.stream(Bukkit.getOfflinePlayers())
                .filter(p -> p.getName() != null && (p.isOnline() || p.getLastSeen() > since)).toList();
        Economy economy = plugin.economy();
        if (economy != null) {
            citadel.board("richest", 21, 6, 21, top("<green><b>💰 RICHEST</b>", players, p -> economy.getBalance(p), economy::format));
        }
        // Above the welcome board, right in front of where players spawn.
        citadel.board("season", 0, 7.4, CitadelBuilder.SPAWN_DZ - 5, "<gold><b>🏆 SEASON</b>\n<gray>" + String.join("\n<gray>", plugin.seasons().summary()));
        citadel.board("clans", -21, 6, -21, plugin.clans().board());
        citadel.board("supporters", 0, 6.5, CitadelBuilder.KEEP - 4, plugin.supporters().board()); // in the hall, over the carpet
        citadel.board("pvp", 21, 6, -21, top("<red><b>⚔ TOP PVP</b>", players,
                p -> p.getStatistic(Statistic.PLAYER_KILLS), v -> String.format("%,d kills", (long) v)));
    }

    private static String top(String title, List<OfflinePlayer> players, ToDoubleFunction<OfflinePlayer> score,
                              java.util.function.DoubleFunction<String> format) {
        StringBuilder text = new StringBuilder(title);
        // Each score once: offline statistics are read from disk.
        Map<OfflinePlayer, Double> scores = new HashMap<>();
        players.forEach(p -> scores.put(p, score.applyAsDouble(p)));
        List<Map.Entry<OfflinePlayer, Double>> best = scores.entrySet().stream().filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<OfflinePlayer, Double>comparingByValue().reversed()).limit(5).toList();
        if (best.isEmpty()) {
            return text.append("\n<gray>Nobody yet. Be the first!").toString();
        }
        for (int i = 0; i < best.size(); i++) {
            text.append("\n<yellow>#").append(i + 1).append(" <white>").append(best.get(i).getKey().getName()).append(" <gray>· ")
                    .append(format.apply(best.get(i).getValue()));
        }
        return text.toString();
    }
}
