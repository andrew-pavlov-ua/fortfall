package io.github.andrew_pavlov_ua.fortfall.commands;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.items.CustomItem;
import org.bukkit.inventory.ItemStack;
import io.github.andrew_pavlov_ua.fortfall.menus.AdminMenu;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

public final class FortfallCommand implements BasicCommand {
    private static final String USAGE = "Usage: /fortfall events | showcase | spawn build | spawn preview | season end | give <player> <item> [amount] [tier] | reload | backup | starfall [warning seconds|stop]";
    private final FortfallPlugin plugin;

    public FortfallCommand(FortfallPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        CommandSender sender = stack.getSender();
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            plugin.reloadConfig();
            sender.sendPlainMessage("FORTFALL config reloaded.");
            return;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("showcase")) {
            if (stack.getExecutor() instanceof Player player) {
                player.sendMessage(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(
                        io.github.andrew_pavlov_ua.fortfall.raid.ShowcaseBase.build(plugin, player)));
            } else {
                sender.sendPlainMessage("Players only: it's built under where you stand.");
            }
            return;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("events")) {
            if (stack.getExecutor() instanceof Player player) {
                AdminMenu.open(plugin, player);
            } else {
                sender.sendPlainMessage("Players only. From the console use /fortfall starfall [seconds].");
            }
            return;
        }
        if (args.length >= 1 && args[0].equalsIgnoreCase("starfall")) {
            if (args.length == 2 && args[1].equalsIgnoreCase("stop")) {
                plugin.starfall().stop();
                sender.sendPlainMessage("Starfall stopped.");
                return;
            }
            int warning = plugin.getConfig().getInt("starfall.warning-minutes", 5) * 60;
            try {
                warning = args.length == 2 ? Math.clamp(Integer.parseInt(args[1]), 1, 3600) : warning;
            } catch (NumberFormatException exception) {
                sender.sendPlainMessage(USAGE);
                return;
            }
            sender.sendPlainMessage(plugin.starfall().start(warning));
            return;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("season") && args[1].equalsIgnoreCase("end")) {
            sender.sendPlainMessage(plugin.seasons().end());
            return;
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("spawn")) {
            if (args[1].equalsIgnoreCase("preview")) {
                sender.sendPlainMessage(plugin.citadel().preview());
            } else if (args[1].equalsIgnoreCase("build")) {
                sender.sendPlainMessage(plugin.citadel().build());
            } else {
                sender.sendPlainMessage(USAGE);
            }
            return;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("backup")) {
            sender.sendPlainMessage(plugin.backups().run(sender) ? "Backup started..." : "A backup is already running.");
            return;
        }
        if (args.length < 3 || !args[0].equalsIgnoreCase("give")) {
            sender.sendPlainMessage(USAGE);
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        CustomItem type = CustomItem.fromId(args[2]);
        if (target == null || type == null) {
            sender.sendPlainMessage(target == null ? "That player must be online." : "Unknown item. Try tab-complete.");
            return;
        }
        int amount;
        int tier;
        try {
            amount = args.length > 3 ? Math.clamp(Integer.parseInt(args[3]), 1, 64) : 1;
            tier = args.length > 4 ? Math.clamp(Integer.parseInt(args[4]), 1, 5) : 1;
        } catch (NumberFormatException exception) {
            sender.sendPlainMessage(USAGE);
            return;
        }
        ItemStack given = type == CustomItem.FORTRESS_HEART ? plugin.hearts().heartItem(tier) : plugin.items().create(type, amount, tier);
        int count = given.getAmount(); // a Heart is always one; addItem may change the stack
        target.getInventory().addItem(given)
                .values().forEach(left -> target.getWorld().dropItemNaturally(target.getLocation(), left));
        sender.sendPlainMessage("Gave " + count + "x " + type.id() + " to " + target.getName() + ".");
    }

    @Override
    public @NotNull Collection<String> suggest(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        if (args.length <= 1) {
            return List.of("events", "showcase", "spawn", "season", "give", "reload", "backup", "starfall");
        }
        if (args[0].equalsIgnoreCase("season")) {
            return args.length == 2 ? List.of("end") : List.of();
        }
        if (args[0].equalsIgnoreCase("spawn")) {
            return args.length == 2 ? List.of("build", "preview") : List.of();
        }
        if (!args[0].equalsIgnoreCase("give")) {
            return List.of();
        }
        if (args.length == 2) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        }
        if (args.length == 3) {
            return Arrays.stream(CustomItem.values()).map(CustomItem::id).filter(id -> id.startsWith(args[2].toLowerCase())).toList();
        }
        return List.of();
    }

    @Override
    public @Nullable String permission() {
        return "fortfall.admin";
    }
}
