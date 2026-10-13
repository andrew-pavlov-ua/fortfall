package io.github.andrew_pavlov_ua.fortfall.pvp;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Announces kill streaks (3, 5, 10, then every 5) and who ended a big one. Bragging only: no money, since alts could
 * farm it. Streaks live in memory and end on death or restart.
 */
public final class KillStreaks implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final Map<UUID, Integer> streaks = new HashMap<>();

    static boolean announce(int streak) {
        return streak == 3 || streak == 5 || (streak >= 10 && streak % 5 == 0);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        int ended = streaks.getOrDefault(victim.getUniqueId(), 0);
        streaks.remove(victim.getUniqueId());
        if (killer == null || killer.equals(victim)) {
            return;
        }
        int streak = streaks.merge(killer.getUniqueId(), 1, Integer::sum);
        if (ended >= 3) {
            Bukkit.broadcast(MM.deserialize("<red>⚔ <yellow>" + killer.getName() + "</yellow> ended <yellow>" + victim.getName()
                    + "'s</yellow> " + ended + "-kill streak!"));
        }
        if (announce(streak)) {
            Bukkit.broadcast(MM.deserialize("<gold>🔥 <yellow>" + killer.getName() + "</yellow> is on a <red><b>" + streak
                    + "-kill streak</b></red>! " + (streak >= 10 ? "Someone stop them!" : "")));
        }
    }
}
