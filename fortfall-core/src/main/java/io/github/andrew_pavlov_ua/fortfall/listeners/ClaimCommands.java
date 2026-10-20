package io.github.andrew_pavlov_ua.fortfall.listeners;

import com.destroystokyo.paper.event.server.AsyncTabCompleteEvent;
import me.ryanhamshire.GriefPrevention.ClaimPermission;
import me.ryanhamshire.GriefPrevention.DataStore;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import me.ryanhamshire.GriefPrevention.events.ClaimPermissionCheckEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Every GriefPrevention claim command under one name: /claim delete, /claim trust Steve... are rewritten to GP's own
 * commands (so GP's permissions still apply). Plain /claim and /claim <radius> stay GP's "claim around me".
 * Also sets the per-rank bonus claim blocks.
 */
public final class ClaimCommands implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    /** /claim <sub> -> GP command, in the order /claim help lists them. */
    static final Map<String, String> SUBCOMMANDS = new LinkedHashMap<>();

    static {
        SUBCOMMANDS.put("list", "claimslist");
        SUBCOMMANDS.put("delete", "abandonclaim");
        SUBCOMMANDS.put("deleteall", "abandonallclaims");
        SUBCOMMANDS.put("trust", "trust");
        SUBCOMMANDS.put("untrust", "untrust");
        SUBCOMMANDS.put("trustlist", "trustlist");
        SUBCOMMANDS.put("access", "accesstrust");
        SUBCOMMANDS.put("container", "containertrust");
        SUBCOMMANDS.put("manager", "permissiontrust");
        SUBCOMMANDS.put("extend", "extendclaim");
        SUBCOMMANDS.put("subdivide", "subdivideclaims");
        SUBCOMMANDS.put("basic", "basicclaims");
        SUBCOMMANDS.put("transfer", "transferclaim");
        SUBCOMMANDS.put("admin", "adminclaims");
        SUBCOMMANDS.put("remove", "deleteclaim");
        SUBCOMMANDS.put("removeall", "deleteallclaims");
        SUBCOMMANDS.put("blocks", "adjustbonusclaimblocks");
        SUBCOMMANDS.put("ignore", "ignoreclaims");
    }

    private static final String HELP = """
            <gold><b>Claims</b></gold> <gray>(golden shovel: right-click two corners; stick: see borders)
            <yellow>/claim</yellow> <gray>claim the land around you   <yellow>/claim list</yellow> <gray>your claims and blocks
            <yellow>/claim delete</yellow> <gray>delete the claim you stand in   <yellow>/claim deleteall</yellow>
            <yellow>/claim trust|untrust <player></yellow> <gray>build + containers   <yellow>/claim trustlist</yellow>
            <yellow>/claim access|container|manager <player></yellow> <gray>doors only / chests / can trust others
            <yellow>/claim extend <blocks></yellow> <gray>grow where you look   <yellow>/claim subdivide</yellow> <gray>/ <yellow>basic</yellow> <gray>shovel modes
            <yellow>/claim height|deep [blocks]</yellow> <gray>how high and deep your claim is protected   <yellow>/claim transfer <player></yellow>
            <gray>Staff: <yellow>/claim admin</yellow><gray>, <yellow>remove</yellow><gray>, <yellow>removeall <player></yellow><gray>, <yellow>blocks <player> <amount></yellow><gray>, <yellow>ignore</yellow>""";

    /** Staff (griefprevention.ignoreclaims: Mods and up) may build, open and use in any player claim without toggling /ignoreclaims. */
    // Not ignoreCancelled: GP marks the check cancelled exactly when it denies, which is the case we override.
    @EventHandler
    public void onClaimCheck(ClaimPermissionCheckEvent event) {
        ClaimPermission needed = event.getRequiredPermission();
        if (event.getCheckedPlayer() != null && event.getCheckedPlayer().hasPermission("griefprevention.ignoreclaims") && !event.getClaim().isAdminClaim()
                && (needed == ClaimPermission.Build || needed == ClaimPermission.Container || needed == ClaimPermission.Access)) {
            event.setDenialReason(null);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String message = event.getMessage();
        if (isHelp(message)) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(MM.deserialize(HELP));
            return;
        }
        String rewritten = rewrite(message);
        if (rewritten != null) {
            event.setMessage(rewritten);
        }
    }

    @EventHandler
    public void onTabComplete(AsyncTabCompleteEvent event) {
        String[] parts = event.getBuffer().split(" ", -1);
        if (event.isCommand() && parts.length == 2 && label(parts[0]).equals("claim")) {
            String typed = parts[1].toLowerCase(Locale.ROOT);
            event.setCompletions(java.util.stream.Stream.concat(java.util.stream.Stream.of("help", "height", "deep"), SUBCOMMANDS.keySet().stream())
                    .filter(sub -> sub.startsWith(typed)).toList());
            event.setHandled(true);
        }
    }

    /** "/claim trust Steve" -> "/trust Steve"; null when it isn't a /claim subcommand (plain /claim, /claim 10). */
    static @Nullable String rewrite(String message) {
        String[] parts = message.split(" ", 3);
        if (parts.length < 2 || !label(parts[0]).equals("claim")) {
            return null;
        }
        String target = SUBCOMMANDS.get(parts[1].toLowerCase(Locale.ROOT));
        if (target == null) {
            return null;
        }
        return "/" + target + (parts.length == 3 ? " " + parts[2] : "");
    }

    static boolean isHelp(String message) {
        String[] parts = message.trim().split(" ");
        return parts.length == 2 && label(parts[0]).equals("claim") && parts[1].equalsIgnoreCase("help");
    }

    private static String label(String first) {
        String label = first.startsWith("/") ? first.substring(1).toLowerCase(Locale.ROOT) : "";
        return label.startsWith("griefprevention:") ? label.substring("griefprevention:".length()) : label;
    }

    /**
     * Bonus claim blocks per rank (GriefPrevention adds them for each group.<rank> a player has, so they stack up the
     * ladder). GP only offers "adjust", so set each to the configured value by adjusting by the difference.
     */
    public static void syncRankBonuses(JavaPlugin plugin) {
        ConfigurationSection bonuses = plugin.getConfig().getConfigurationSection("claim-blocks");
        if (bonuses == null) {
            return;
        }
        DataStore store = GriefPrevention.instance.dataStore;
        for (String rank : bonuses.getKeys(false)) {
            String permission = "group." + rank;
            int current = store.adjustGroupBonusBlocks(permission, 0);
            int wanted = bonuses.getInt(rank);
            if (current != wanted) {
                store.adjustGroupBonusBlocks(permission, wanted - current);
            }
        }
    }
}
