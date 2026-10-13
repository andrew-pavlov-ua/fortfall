package io.github.andrew_pavlov_ua.fortfall.listeners;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Per-rank /rtp cooldowns. EzRTP's own group cooldowns never apply (Bukkit reads its "group.vip" keys as nested
 * sections), so EzRTP runs with no cooldown and this listener enforces it.
 * shortcut: the cooldown starts when /rtp is typed, even if EzRTP then finds no safe spot; kept in memory only.
 */
public final class RtpCooldown implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final JavaPlugin plugin;
    private final Map<UUID, Long> readyAt = new HashMap<>(); // kept after quit so relogging doesn't reset it

    public RtpCooldown(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String label = event.getMessage().substring(1).split(" ", 2)[0].toLowerCase(Locale.ROOT);
        Player player = event.getPlayer();
        if ((!label.equals("rtp") && !label.equals("ezrtp:rtp")) || player.hasPermission("ezrtp.bypass.cooldown")) {
            return;
        }
        long now = System.currentTimeMillis();
        long ready = readyAt.getOrDefault(player.getUniqueId(), 0L);
        if (ready > now) {
            event.setCancelled(true);
            player.sendMessage(MM.deserialize("<red>You can use /rtp again in " + (ready - now + 999) / 1000 + "s. <gray>Higher /ranks wait less."));
            return;
        }
        readyAt.put(player.getUniqueId(), now + cooldownSeconds(player) * 1000L);
    }

    /** First rank in rtp-cooldown.ranks the player is in (LuckPerms grants group.<rank>), else the default. */
    private int cooldownSeconds(Player player) {
        ConfigurationSection ranks = plugin.getConfig().getConfigurationSection("rtp-cooldown.ranks");
        if (ranks != null) {
            for (String rank : ranks.getKeys(false)) {
                if (player.hasPermission("group." + rank)) {
                    return ranks.getInt(rank);
                }
            }
        }
        return plugin.getConfig().getInt("rtp-cooldown.default", 30);
    }
}
