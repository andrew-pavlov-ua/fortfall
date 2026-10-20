package io.github.andrew_pavlov_ua.fortfall.pwarp;

import com.earth2me.essentials.Essentials;
import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.menus.MainMenu;
import io.github.andrew_pavlov_ua.fortfall.menus.Menu;
import io.github.andrew_pavlov_ua.fortfall.menus.TextPrompt;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.ClaimPermission;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

import static io.github.andrew_pavlov_ua.fortfall.menus.Menu.item;

/**
 * /pwarp: player warps. Players publish a warp (a shop, a base entrance...) where they are allowed to build; everyone
 * can browse them by popularity and teleport there with the normal Essentials warmup. Blocked in PvP combat.
 */
public final class PlayerWarps implements BasicCommand {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final Pattern NAME = Pattern.compile("[a-z0-9_]{2,16}");

    private final FortfallPlugin plugin;
    private final File file;
    private final YamlConfiguration data;

    public PlayerWarps(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "pwarps.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    /** Lowercase name if valid, else null. */
    static @Nullable String clean(String name) {
        String lower = name.trim().toLowerCase(Locale.ROOT);
        return NAME.matcher(lower).matches() ? lower : null;
    }

    @Override
    public void execute(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        if (!(stack.getExecutor() instanceof Player player)) {
            stack.getSender().sendPlainMessage("Players only.");
            return;
        }
        if (args.length == 0) {
            open(player);
        } else if (args.length == 2 && args[0].equalsIgnoreCase("set")) {
            set(player, args[1]);
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("delete") || args[0].equalsIgnoreCase("remove"))) {
            delete(player, args[1]);
        } else if (args.length == 1) {
            go(player, args[0]);
        } else {
            player.sendMessage(MM.deserialize("<gray>/pwarp · /pwarp <name> · /pwarp set <name> · /pwarp delete <name>"));
        }
    }

    @Override
    public @NotNull Collection<String> suggest(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        if (args.length <= 1) {
            List<String> all = new java.util.ArrayList<>(List.of("set", "delete"));
            all.addAll(data.getKeys(false));
            return all;
        }
        return List.of();
    }

    public int limit(Player player) {
        return player.hasPermission("group.vipplus") ? plugin.getConfig().getInt("pwarps.max-vipplus", 5) : plugin.getConfig().getInt("pwarps.max", 2);
    }

    private List<String> owned(UUID owner) {
        return data.getKeys(false).stream().filter(k -> owner.toString().equals(data.getString(k + ".owner"))).toList();
    }

    void set(Player player, String rawName) {
        String name = clean(rawName);
        Location at = player.getLocation();
        Claim claim = GriefPrevention.instance.dataStore.getClaimAt(at, true, null);
        String error = null;
        if (name == null) {
            error = "Warp names are 2-16 letters, numbers or _.";
        } else if (data.contains(name) && !player.getUniqueId().toString().equals(data.getString(name + ".owner"))) {
            error = "That name is taken.";
        } else if (!data.contains(name) && owned(player.getUniqueId()).size() >= limit(player)) {
            error = "You have " + limit(player) + " warps already (VIP+ gets " + plugin.getConfig().getInt("pwarps.max-vipplus", 5) + "). Delete one first.";
        } else if (claim != null && claim.checkPermission(player, ClaimPermission.Build, null) != null) {
            error = "You can only set a warp where you can build (your claim or the wild).";
        }
        if (error != null) {
            player.sendMessage(MM.deserialize("<red>" + error));
            return;
        }
        data.set(name + ".owner", player.getUniqueId().toString());
        data.set(name + ".world", at.getWorld().getName());
        data.set(name + ".x", at.getX());
        data.set(name + ".y", at.getY());
        data.set(name + ".z", at.getZ());
        data.set(name + ".yaw", at.getYaw());
        data.set(name + ".visits", data.getInt(name + ".visits"));
        save();
        player.sendMessage(MM.deserialize("<green>Warp <white>" + name + "</white> set here. Anyone can now visit with <yellow>/pwarp " + name + "</yellow>."));
    }

    void delete(Player player, String rawName) {
        String name = clean(rawName);
        if (name == null || !data.contains(name)) {
            player.sendMessage(MM.deserialize("<red>No warp with that name."));
            return;
        }
        if (!player.getUniqueId().toString().equals(data.getString(name + ".owner")) && !player.hasPermission("fortfall.admin")) {
            player.sendMessage(MM.deserialize("<red>That's not your warp."));
            return;
        }
        data.set(name, null);
        save();
        player.sendMessage(MM.deserialize("<gray>Warp " + name + " deleted."));
    }

    void go(Player player, String rawName) {
        String name = clean(rawName);
        ConfigurationSection warp = name == null ? null : data.getConfigurationSection(name);
        World world = warp == null ? null : Bukkit.getWorld(warp.getString("world", ""));
        if (warp == null || world == null) {
            player.sendMessage(MM.deserialize("<red>No warp with that name. Browse them with /pwarp."));
            return;
        }
        if (GriefPrevention.instance.dataStore.getPlayerData(player.getUniqueId()).inPvpCombat()) {
            player.sendMessage(MM.deserialize("<red>You can't warp while in PvP combat."));
            return;
        }
        Location to = new Location(world, warp.getDouble("x"), warp.getDouble("y"), warp.getDouble("z"), (float) warp.getDouble("yaw"), 0);
        // The spot may have been claimed since, or the owner untrusted: a warp must never be a way past someone's walls.
        Claim claim = GriefPrevention.instance.dataStore.getClaimAt(to, true, null);
        String owner = warp.getString("owner");
        if (claim != null && (owner == null || claim.checkPermission(UUID.fromString(owner), ClaimPermission.Build, null) != null)) {
            player.sendMessage(MM.deserialize("<red>That warp is now inside a claim its owner can't build in, so it's closed."));
            return;
        }
        if (!player.getUniqueId().toString().equals(warp.getString("owner"))) {
            warp.set("visits", warp.getInt("visits") + 1);
            save();
        }
        if (Bukkit.getPluginManager().getPlugin("Essentials") instanceof Essentials essentials) {
            // Essentials' teleport: warmup, cancel on move, safe landing - same as /home and /warp.
            essentials.getUser(player).getAsyncTeleport().teleport(to, null, PlayerTeleportEvent.TeleportCause.COMMAND, new CompletableFuture<>());
        } else {
            player.teleportAsync(to);
        }
    }

    public void open(Player player) {
        List<String> warps = data.getKeys(false).stream()
                .sorted(Comparator.comparingInt((String k) -> data.getInt(k + ".visits")).reversed()).limit(45).toList();
        Menu menu = new Menu(54, MM.deserialize("<dark_gray>Player warps"));
        for (int i = 0; i < warps.size(); i++) {
            String name = warps.get(i);
            UUID owner = UUID.fromString(data.getString(name + ".owner", new UUID(0, 0).toString()));
            boolean mine = owner.equals(player.getUniqueId());
            String ownerName = Bukkit.getOfflinePlayer(owner).getName();
            menu.set(i, item(mine ? Material.ENDER_EYE : Material.ENDER_PEARL, "<aqua><b>" + name, "By " + (ownerName == null ? "someone" : ownerName),
                    data.getInt(name + ".visits") + " visits", "", "<yellow>Click to teleport", mine ? "<red>Shift + right-click: delete" : ""),
                    (p, click) -> {
                        p.closeInventory();
                        if (mine && click == ClickType.SHIFT_RIGHT) {
                            delete(p, name);
                        } else {
                            go(p, name);
                        }
                    });
        }
        if (warps.isEmpty()) {
            menu.set(22, item(Material.PAPER, "<gray>No warps yet", "Set one at your shop or base!"), p -> {});
        }
        int mine = owned(player.getUniqueId()).size();
        menu.set(49, item(Material.LODESTONE, "<green><b>Set a warp here", "Others can teleport to this spot.",
                "Only where you can build.", mine + "/" + limit(player) + " used"),
                p -> TextPrompt.ask(plugin, p, "New player warp", "Name it (2-16 letters, numbers or _). Everyone will see it.",
                        "Warp name", "", answer -> set(p, answer)));
        menu.back(p -> MainMenu.open(plugin, p));
        player.openInventory(menu.getInventory());
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save pwarps.yml: " + exception.getMessage());
        }
    }
}
