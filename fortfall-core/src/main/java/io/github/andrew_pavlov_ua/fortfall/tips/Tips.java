package io.github.andrew_pavlov_ua.fortfall.tips;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/** A rotating tip in chat every few minutes (config "tips"), so new players discover the systems. */
public final class Tips {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private int next;

    public Tips(JavaPlugin plugin) {
        long period = Math.max(1, plugin.getConfig().getLong("tips.interval-minutes", 10)) * 1200L;
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            List<String> tips = plugin.getConfig().getStringList("tips.messages");
            if (tips.isEmpty() || Bukkit.getOnlinePlayers().isEmpty()) {
                return;
            }
            Bukkit.broadcast(MM.deserialize("<gold>💡 Tip:</gold> <gray>" + tips.get(next++ % tips.size())));
        }, period, period);
    }
}
