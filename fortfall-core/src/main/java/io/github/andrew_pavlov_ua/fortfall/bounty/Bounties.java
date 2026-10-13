package io.github.andrew_pavlov_ua.fortfall.bounty;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.menus.Menu;
import io.github.andrew_pavlov_ua.fortfall.menus.TextPrompt;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.github.andrew_pavlov_ua.fortfall.menus.Menu.item;

/**
 * /bounty: pay to put money on a player's head; whoever kills them collects all of it. Bounties stack and stay until
 * claimed. Friends can't damage each other, so friends can't farm each other's bounty.
 */
public final class Bounties implements Listener, BasicCommand {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final FortfallPlugin plugin;
    private final File file;
    private final Map<UUID, Double> bounties = new HashMap<>();

    public Bounties(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "bounties.yml");
        YamlConfiguration data = YamlConfiguration.loadConfiguration(file);
        for (String id : data.getKeys(false)) {
            bounties.put(UUID.fromString(id), data.getDouble(id));
        }
    }

    @Override
    public void execute(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        if (!(stack.getExecutor() instanceof Player player)) {
            stack.getSender().sendPlainMessage("Players only.");
            return;
        }
        if (args.length == 0) {
            open(player);
            return;
        }
        if (args.length != 2) {
            player.sendMessage(MM.deserialize("<gray>Usage: <yellow>/bounty <player> <amount></yellow>, or just <yellow>/bounty</yellow> for the menu."));
            return;
        }
        place(player, Bukkit.getOfflinePlayerIfCached(args[0]), args[1]);
    }

    @Override
    public @NotNull Collection<String> suggest(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        return args.length <= 1 ? Bukkit.getOnlinePlayers().stream().map(Player::getName).toList() : List.of();
    }

    /** Validates everything a player typed; money only moves when it all checks out. */
    void place(Player from, @Nullable OfflinePlayer target, String amountText) {
        Economy economy = plugin.economy();
        double min = plugin.getConfig().getDouble("bounty.min", 500);
        double amount = parse(amountText);
        String error = null;
        if (economy == null) {
            error = "Bounties are unavailable right now.";
        } else if (target == null || target.getName() == null) {
            error = "No player with that name has played here.";
        } else if (target.getUniqueId().equals(from.getUniqueId())) {
            error = "You can't put a bounty on yourself.";
        } else if (plugin.friends().allies(from.getUniqueId()).contains(target.getUniqueId())) {
            error = "That's your friend or clanmate!";
        } else if (Double.isNaN(amount) || amount < min) {
            error = "The minimum bounty is " + economy.format(min) + ".";
        } else if (!economy.has(from, amount) || !economy.withdrawPlayer(from, amount).transactionSuccess()) {
            error = "You don't have " + economy.format(amount) + ".";
        }
        if (error != null) {
            from.sendMessage(MM.deserialize("<red>" + error));
            return;
        }
        double total = bounties.merge(target.getUniqueId(), amount, Double::sum);
        save();
        Bukkit.broadcast(MM.deserialize("<dark_red>☠</dark_red> <yellow>" + from.getName() + "</yellow> <gray>put</gray> <green>" + economy.format(amount)
                + "</green> <gray>on</gray> <red>" + target.getName() + "'s</red> <gray>head! Total bounty:</gray> <green>" + economy.format(total)));
    }

    /** Accepts 5000, 5,000, $5000, 5k, 1.5m; whole dollars. NaN if it isn't at least $1. */
    static double parse(String text) {
        String s = text.trim().toLowerCase().replace("$", "").replace(",", "");
        double factor = 1;
        if (s.endsWith("k")) {
            factor = 1_000;
        } else if (s.endsWith("m")) {
            factor = 1_000_000;
        }
        if (factor > 1) {
            s = s.substring(0, s.length() - 1);
        }
        try {
            double value = Double.parseDouble(s) * factor;
            return Double.isFinite(value) && value >= 1 ? Math.floor(value) : Double.NaN; // whole dollars
        } catch (NumberFormatException exception) {
            return Double.NaN;
        }
    }

    /** Current bounty on a player, 0 if none. */
    public double on(UUID player) {
        return bounties.getOrDefault(player, 0.0);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim) || plugin.economy() == null) {
            return;
        }
        Double reward = bounties.remove(victim.getUniqueId());
        if (reward == null) {
            return;
        }
        save();
        plugin.economy().depositPlayer(killer, reward);
        Bukkit.broadcast(MM.deserialize("<dark_red>☠</dark_red> <yellow>" + killer.getName() + "</yellow> <gray>collected the</gray> <green>"
                + plugin.economy().format(reward) + "</green> <gray>bounty on</gray> <red>" + victim.getName() + "</red><gray>!"));
        killer.playSound(killer, Sound.ENTITY_PLAYER_LEVELUP, 1f, 0.8f);
    }

    public void open(Player player) {
        Economy economy = plugin.economy();
        List<Map.Entry<UUID, Double>> top = bounties.entrySet().stream()
                .sorted(Map.Entry.<UUID, Double>comparingByValue().reversed()).limit(27).toList();
        Menu menu = new Menu(36, MM.deserialize("<dark_gray>☠ Bounties"));
        for (int i = 0; i < top.size(); i++) {
            OfflinePlayer target = Bukkit.getOfflinePlayer(top.get(i).getKey());
            String amount = economy == null ? String.valueOf(top.get(i).getValue()) : economy.format(top.get(i).getValue());
            menu.set(i, head(target, "<red><b>" + target.getName(), "Bounty: <green>" + amount, "Kill them to collect it all",
                    "", "<yellow>Click to add more"), p -> askAmount(p, target));
        }
        menu.set(31, item(Material.WITHER_SKELETON_SKULL, "<dark_red><b>Place a bounty", "Pick an online player, then the amount",
                "Min " + (economy == null ? "" : economy.format(plugin.getConfig().getDouble("bounty.min", 500)))), this::pickTarget);
        if (top.isEmpty()) {
            menu.set(13, item(Material.PAPER, "<gray>No bounties yet", "Be the first to put a price on someone"), p -> {});
        }
        menu.back(p -> io.github.andrew_pavlov_ua.fortfall.menus.MainMenu.open(plugin, p));
        player.openInventory(menu.getInventory());
    }

    private void pickTarget(Player player) {
        List<? extends Player> online = Bukkit.getOnlinePlayers().stream().filter(p -> p != player).limit(45).toList();
        Menu menu = new Menu(online.size() + 9, MM.deserialize("<dark_gray>Put a bounty on..."));
        for (int i = 0; i < online.size(); i++) {
            Player target = online.get(i);
            menu.set(i, head(target, "<white>" + target.getName(), "Click, then enter the amount"), p -> askAmount(p, target));
        }
        if (online.isEmpty()) {
            menu.set(4, item(Material.PAPER, "<gray>Nobody else is online", "Or type /bounty <name> <amount>"), p -> {});
        }
        menu.back(this::open);
        player.openInventory(menu.getInventory());
    }

    private void askAmount(Player player, OfflinePlayer target) {
        player.closeInventory();
        TextPrompt.ask(plugin, player, "Bounty on " + target.getName(), "Paid now from your balance. Whoever kills "
                + target.getName() + " gets the whole bounty. Examples: 5000, 5k, 1.5m", "Amount", "", answer -> place(player, target, answer));
    }

    private static ItemStack head(OfflinePlayer owner, String name, String... lore) {
        ItemStack head = item(Material.PLAYER_HEAD, name, lore);
        head.editMeta(SkullMeta.class, meta -> meta.setOwningPlayer(owner));
        return head;
    }

    private void save() {
        YamlConfiguration data = new YamlConfiguration();
        bounties.forEach((id, amount) -> data.set(id.toString(), amount));
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save bounties.yml: " + exception.getMessage());
        }
    }
}
