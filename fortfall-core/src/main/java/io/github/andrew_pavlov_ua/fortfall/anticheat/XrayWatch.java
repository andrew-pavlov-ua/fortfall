package io.github.andrew_pavlov_ua.fortfall.anticheat;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * X-ray alerts on top of Paper's anti-xray: counts the ore veins each player mines in a sliding window
 * and tells staff (fortfall.xray.alerts) when a count passes its threshold.
 */
public final class XrayWatch implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final JavaPlugin plugin;
    private final Map<UUID, VeinCounter> counters = new HashMap<>();
    private final Map<String, Long> lastAlert = new HashMap<>();

    public XrayWatch(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        String ore = oreName(block.getType().name());
        FileConfiguration config = plugin.getConfig();
        int threshold = config.getInt("xray.thresholds." + ore, 0);
        if (threshold <= 0 || player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        long now = System.currentTimeMillis();
        int windowMinutes = config.getInt("xray.window-minutes", 15);
        int veins = counters.computeIfAbsent(player.getUniqueId(), id -> new VeinCounter())
                .record(ore, block.getWorld().getName(), block.getX(), block.getY(), block.getZ(), now, windowMinutes * 60_000L);
        String alertKey = player.getUniqueId() + ":" + ore;
        if (veins < threshold || lastAlert.getOrDefault(alertKey, 0L) > now) {
            return;
        }
        lastAlert.put(alertKey, now + config.getInt("xray.alert-cooldown-minutes", 5) * 60_000L);
        String where = block.getX() + " " + block.getY() + " " + block.getZ();
        Component alert = MM.deserialize("<red><b>⚠ X-RAY?</b></red> <white>" + player.getName() + "</white><gray> mined <white>"
                + veins + " " + ore.replace('_', ' ') + "</white> veins in " + windowMinutes + " min, last at <white>" + where
                + "</white> <yellow><click:run_command:'/tp " + player.getName() + "'><hover:show_text:'Teleport to them'>[TP]");
        plugin.getComponentLogger().warn(alert);
        plugin.getServer().getOnlinePlayers().stream()
                .filter(staff -> staff.hasPermission("fortfall.xray.alerts"))
                .forEach(staff -> staff.sendMessage(alert));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        counters.remove(event.getPlayer().getUniqueId());
    }

    /** DEEPSLATE_DIAMOND_ORE and DIAMOND_ORE -> diamond; ANCIENT_DEBRIS -> ancient_debris. */
    static String oreName(String material) {
        return material.toLowerCase(Locale.ROOT).replace("deepslate_", "").replace("_ore", "");
    }
}
