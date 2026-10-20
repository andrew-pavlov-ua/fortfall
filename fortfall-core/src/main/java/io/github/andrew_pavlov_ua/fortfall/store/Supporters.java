package io.github.andrew_pavlov_ua.fortfall.store;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.cases.Cases;
import io.github.andrew_pavlov_ua.fortfall.titles.Titles;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Store purchases made visible: every package also runs {@code storethanks <player> <usd> <package name>} (console).
 * That thanks the buyer in public, gives the Supporter title, and fills the monthly community goal; when it fills,
 * everyone online gets a Cosmetic Key. A spawn board shows the goal and the month's top supporters (names, never
 * amounts). Data in supporters.yml.
 */
public final class Supporters implements BasicCommand {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final FortfallPlugin plugin;
    private final File file;
    private final YamlConfiguration data;

    public Supporters(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "supporters.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    @Override
    public void execute(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        if (!stack.getSender().hasPermission("fortfall.admin")) {
            stack.getSender().sendPlainMessage("Only the console (the store) can run this.");
            return;
        }
        double usd;
        try {
            usd = args.length >= 3 ? Double.parseDouble(args[1].replaceAll("[^0-9.,]", "").replace(",", ".")) : Double.NaN; // Tebex may send "$3.00" or "3.00 USD"
        } catch (NumberFormatException notANumber) {
            usd = Double.NaN;
        }
        OfflinePlayer buyer = args.length >= 1 ? Bukkit.getOfflinePlayerIfCached(args[0]) : null;
        if (buyer == null || Double.isNaN(usd) || usd < 0) {
            stack.getSender().sendPlainMessage("Usage: storethanks <player> <price in USD> <package name>");
            return;
        }
        thank(buyer, usd, String.join(" ", Arrays.copyOfRange(args, 2, args.length)));
    }

    /** Thanks the buyer in public and moves the community goal. */
    void thank(OfflinePlayer buyer, double usd, String packageName) {
        String month = YearMonth.now().toString();
        String name = buyer.getName() == null ? "Someone" : buyer.getName();
        double before = data.getDouble("months." + month + ".total");
        double total = before + usd;
        data.set("months." + month + ".total", total);
        String path = "months." + month + ".players." + buyer.getUniqueId();
        data.set(path, data.getDouble(path) + usd);
        data.set("all-time." + buyer.getUniqueId(), data.getDouble("all-time." + buyer.getUniqueId()) + usd);
        plugin.getLogger().info("Store purchase: " + name + " bought " + packageName + " (" + usd + " USD)");

        Bukkit.broadcast(MM.deserialize("<gradient:#55ffff:#ff55ff><b>💎 " + name + "</b></gradient> <gray>supported the server with <white>"
                + MM.escapeTags(packageName) + "</white>! Thank you! <dark_gray>(/store)"));
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.playSound(online, Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.6f);
        }
        Player player = buyer.getPlayer();
        if (player != null) {
            player.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, player.getLocation().add(0, 1, 0), 60, 0.5, 0.8, 0.5, 0.3);
        }
        plugin.titles().award(buyer.getUniqueId(), Titles.Kind.SUPPORTER);

        double goal = goal();
        if (goal > 0) {
            int was = (int) (before * 100 / goal);
            int now = (int) (total * 100 / goal);
            if (before < goal && total >= goal) {
                Bukkit.broadcast(MM.deserialize("<light_purple><b>🎉 COMMUNITY GOAL REACHED!</b></light_purple> <gray>The supporters filled this month's goal: "
                        + "everyone online gets a <light_purple>Cosmetic Key</light_purple>!"));
                for (Player online : Bukkit.getOnlinePlayers()) {
                    plugin.cases().give(online, Cases.Type.COSMETIC, 1);
                    online.playSound(online, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
                }
            } else if (now / 25 > was / 25 && now < 100) {
                Bukkit.broadcast(MM.deserialize("<aqua>💎 Community goal: <white>" + now + "%</white> of this month's goal. <gray>At 100% everyone online gets a Cosmetic Key."));
            }
        }
        save();
        plugin.citadel().refreshBoards();
    }

    private double goal() {
        return plugin.getConfig().getDouble("store.monthly-goal", 100);
    }

    /** Percent of this month's goal, for /menu and the board. */
    public int percent() {
        double goal = goal();
        return goal <= 0 ? 0 : (int) Math.min(999, data.getDouble("months." + YearMonth.now() + ".total") * 100 / goal);
    }

    /** "[■■■■■□□□□□] 50%" */
    static String bar(int percent) {
        int filled = Math.min(10, percent / 10);
        return "<green>" + "■".repeat(filled) + "<dark_gray>" + "■".repeat(10 - filled) + " <white>" + percent + "%";
    }

    public String goalLine() {
        return "Community goal: " + bar(percent());
    }

    /** Spawn board: the goal bar and this month's top 3 supporters, by name only. */
    public String board() {
        StringBuilder text = new StringBuilder("<gradient:#55ffff:#ff55ff><b>💎 SUPPORTERS</b></gradient>\n<gray>Monthly goal ").append(bar(percent()));
        ConfigurationSection players = data.getConfigurationSection("months." + YearMonth.now() + ".players");
        List<String> top = players == null ? new ArrayList<>() : new ArrayList<>(players.getKeys(false)); // sortable even when empty
        top.sort(Comparator.comparingDouble((String id) -> players.getDouble(id)).reversed());
        if (top.isEmpty()) {
            text.append("\n<gray>Be the first this month: <yellow>/store");
        }
        for (int i = 0; i < Math.min(3, top.size()); i++) {
            String name = Bukkit.getOfflinePlayer(java.util.UUID.fromString(top.get(i))).getName();
            text.append("\n<aqua>#").append(i + 1).append(" <white>").append(name == null ? "?" : name);
        }
        return text.append("\n<gray>At 100%: a Cosmetic Key for everyone online").toString();
    }

    @Override
    public @NotNull java.util.Collection<String> suggest(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        return args.length <= 1 && stack.getSender().hasPermission("fortfall.admin")
                ? Bukkit.getOnlinePlayers().stream().map(Player::getName).toList() : List.of();
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save supporters.yml: " + exception.getMessage());
        }
    }
}
