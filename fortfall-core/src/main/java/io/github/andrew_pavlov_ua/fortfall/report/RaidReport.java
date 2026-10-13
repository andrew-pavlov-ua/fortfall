package io.github.andrew_pavlov_ua.fortfall.report;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.heart.FortressHearts;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What happened to your base while you were offline (Heart cracked, spawners stolen, TNT in your claims), shown when
 * you log back in. Online players already get these as live alerts, so only offline owners are recorded.
 */
public final class RaidReport implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final int MAX_EVENTS = 15;

    private final FortfallPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private boolean dirty;

    public RaidReport(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "raid-reports.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::saveIfDirty, 600L, 600L); // TNT cannons fire a lot
    }

    /** Records one line (MiniMessage) for an offline owner. */
    public void note(@Nullable UUID owner, String line) {
        if (owner == null || Bukkit.getPlayer(owner) != null) {
            return;
        }
        List<String> events = new ArrayList<>(data.getStringList(owner + ".events"));
        events.add(System.currentTimeMillis() + "|" + line);
        data.set(owner + ".events", events.subList(Math.max(0, events.size() - MAX_EVENTS), events.size()));
        dirty = true;
    }

    /** One explosion hit this offline owner's claim. */
    public void blast(@Nullable UUID owner) {
        if (owner != null && Bukkit.getPlayer(owner) == null) {
            data.set(owner + ".blasts", data.getInt(owner + ".blasts") + 1);
            dirty = true;
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        String id = player.getUniqueId().toString();
        if (!data.contains(id)) {
            return;
        }
        int[] tries = {0};
        plugin.getServer().getScheduler().runTaskTimer(plugin, task -> {
            if (!player.isOnline() || ++tries[0] > 24) {
                task.cancel();
                return;
            }
            if (!plugin.isAuthenticated(player)) {
                return;
            }
            task.cancel();
            show(player, id);
        }, 40L, 100L);
    }

    private void show(Player player, String id) {
        List<String> events = data.getStringList(id + ".events");
        int blasts = data.getInt(id + ".blasts");
        data.set(id, null);
        dirty = true;
        if (events.isEmpty() && blasts == 0) {
            return;
        }
        long now = System.currentTimeMillis();
        player.sendMessage(MM.deserialize("<red><b>⚠ While you were away:</b>"));
        for (String event : events) {
            int split = event.indexOf('|');
            long at = Long.parseLong(event.substring(0, split));
            player.sendMessage(MM.deserialize("<dark_gray>" + FortressHearts.duration(now - at) + " ago</dark_gray> " + event.substring(split + 1)));
        }
        if (blasts > 0) {
            player.sendMessage(MM.deserialize("<gray>💥 " + blasts + " explosion" + (blasts == 1 ? "" : "s") + " hit your claims."));
        }
        player.showTitle(Title.title(MM.deserialize("<red><b>⚠ You were raided"), MM.deserialize("<gray>See chat for what happened")));
        player.playSound(player, Sound.ENTITY_WITHER_SPAWN, 0.5f, 1.2f);
    }

    private void saveIfDirty() {
        if (!dirty) {
            return;
        }
        try {
            data.save(file);
            dirty = false;
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save raid-reports.yml: " + exception.getMessage());
        }
    }

    public void save() {
        saveIfDirty();
    }
}
