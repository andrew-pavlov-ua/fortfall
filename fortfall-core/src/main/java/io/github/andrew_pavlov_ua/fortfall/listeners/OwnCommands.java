package io.github.andrew_pavlov_ua.fortfall.listeners;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Set;

/** Commands another plugin also claims (Essentials has /recipes as an alias of /recipe) are sent to ours explicitly. */
public final class OwnCommands implements Listener {
    private static final Set<String> OURS = Set.of("recipes");

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String rewritten = rewrite(event.getMessage());
        if (rewritten != null) {
            event.setMessage(rewritten);
        }
    }

    /** "/recipes x" -> "/fortfallcore:recipes x"; null when not one of ours. */
    static @Nullable String rewrite(String message) {
        String[] parts = message.split(" ", 2);
        String label = parts[0].substring(1).toLowerCase(Locale.ROOT);
        return message.startsWith("/") && OURS.contains(label)
                ? "/fortfallcore:" + label + (parts.length > 1 ? " " + parts[1] : "") : null;
    }
}
