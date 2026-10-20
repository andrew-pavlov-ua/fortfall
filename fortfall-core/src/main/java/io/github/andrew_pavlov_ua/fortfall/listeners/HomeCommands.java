package io.github.andrew_pavlov_ua.fortfall.listeners;

import com.destroystokyo.paper.event.server.AsyncTabCompleteEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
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

/** Lets the owner visit anyone's home with /home NAME PLAYER, lets players use numbers as home names (Essentials rejects them, so "2" is stored as "home2") and disables bed homes. */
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
        String other = otherHome(event.getMessage());
        if (other != null) {
            if (!event.getPlayer().hasPermission("fortfall.home.others")) {
                event.setCancelled(true); // to everyone but the owner this form doesn't exist: same error as a typo
                event.getPlayer().sendMessage(Component.translatable("command.unknown.command", NamedTextColor.RED));
                event.getPlayer().sendMessage(Component.text(event.getMessage().substring(1), NamedTextColor.GRAY)
                        .append(Component.translatable("command.context.here", NamedTextColor.RED, TextDecoration.ITALIC)));
                return;
            }
            event.setMessage(other);
        }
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

    /** "/home NAME PLAYER" (owner only) -> Essentials' "/home PLAYER:NAME"; null for any other command. */
    static @Nullable String otherHome(String message) {
        String[] parts = message.trim().split(" +");
        if (parts.length != 3 || !Set.of("home", "ehome").contains(label(message)) || parts[1].contains(":")) {
            return null;
        }
        return parts[0] + " " + parts[2] + ":" + parts[1];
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
