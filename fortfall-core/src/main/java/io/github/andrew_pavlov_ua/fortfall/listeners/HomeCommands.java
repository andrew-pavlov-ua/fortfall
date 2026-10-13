package io.github.andrew_pavlov_ua.fortfall.listeners;

import com.destroystokyo.paper.event.server.AsyncTabCompleteEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.TabCompleteEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Lets players use numbers as home names (Essentials rejects them, so "2" is stored as "home2") and disables bed homes. */
public final class HomeCommands implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final Set<String> SETHOME = Set.of("sethome", "esethome", "createhome", "ecreatehome");
    private static final List<String> EXAMPLE_NAMES = List.of("home", "base", "farm", "1", "2", "3");
    private static final Component NAME_HINT = MM.deserialize("<yellow>Home name</yellow><gray>: any word or number. /homes lists yours.");
    private static final Set<String> COMMANDS = Set.of("home", "ehome", "homes", "ehomes",
            "sethome", "esethome", "createhome", "ecreatehome",
            "delhome", "edelhome", "remhome", "eremhome", "rmhome", "ermhome");

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String rewritten = rewrite(event.getMessage());
        if (rewritten == null) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(MM.deserialize("<red>Bed homes are disabled. Use <yellow>/sethome <name></yellow> (numbers work too)."));
        } else {
            event.setMessage(rewritten);
        }
    }

    /** Typing "/sethome " shows example names with a tooltip, so players see what the argument is. */
    @EventHandler
    public void onSethomeHint(AsyncTabCompleteEvent event) {
        String[] parts = event.getBuffer().split(" ", -1);
        if (!event.isCommand() || parts.length != 2 || !SETHOME.contains(label(event.getBuffer()))) {
            return;
        }
        String typed = parts[1].toLowerCase(Locale.ROOT);
        event.completions(EXAMPLE_NAMES.stream().filter(name -> name.startsWith(typed))
                .map(name -> AsyncTabCompleteEvent.Completion.completion(name, NAME_HINT)).toList());
        event.setHandled(true);
    }

    @EventHandler
    public void onTabComplete(TabCompleteEvent event) {
        if (isHomeCommand(event.getBuffer())) {
            event.setCompletions(event.getCompletions().stream().filter(c -> !c.equalsIgnoreCase("bed") && !c.toLowerCase(Locale.ROOT).endsWith(":bed")).toList());
        }
    }

    /** The command with a numeric home name turned into home<N>; null for a bed home; unchanged otherwise. */
    static @Nullable String rewrite(String message) {
        String[] parts = message.split(" ", -1);
        if (!isHomeCommand(message) || parts.length < 2) {
            return message;
        }
        String arg = parts[1];
        int colon = arg.lastIndexOf(':'); // "player:home" form used by staff
        String owner = arg.substring(0, colon + 1);
        String home = arg.substring(colon + 1);
        if (home.equalsIgnoreCase("bed")) {
            return null;
        }
        if (home.matches("\\d+")) {
            parts[1] = owner + "home" + home;
            return String.join(" ", parts);
        }
        return message;
    }

    private static boolean isHomeCommand(String message) {
        return COMMANDS.contains(label(message));
    }

    /** "/essentials:sethome x" -> "sethome"; "" when not a command. */
    private static String label(String message) {
        if (!message.startsWith("/")) {
            return "";
        }
        String label = message.substring(1).split(" ", 2)[0].toLowerCase(Locale.ROOT);
        return label.startsWith("essentials:") ? label.substring("essentials:".length()) : label;
    }
}
