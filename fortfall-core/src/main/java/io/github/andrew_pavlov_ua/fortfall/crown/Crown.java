package io.github.andrew_pavlov_ua.fortfall.crown;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.heart.FortressHearts;
import io.github.andrew_pavlov_ua.fortfall.heart.HeartStore.Heart;
import io.github.andrew_pavlov_ua.fortfall.titles.Titles;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * The Crown: whoever owns the strongest Fortress Heart wears it (👑 suffix in chat and tab). The server keeps
 * announcing roughly where that Heart is, and the Crown pays into its Treasury every hour, so the prize keeps growing
 * until someone cracks it (cracking drops a level, which usually passes the Crown on). Checked once a minute.
 */
public final class Crown {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final int SUFFIX_PRIORITY = 200; // above titles (100), so the crown shows while held

    private final FortfallPlugin plugin;
    private final File file;
    private @Nullable UUID holder;
    private long nextHint;
    private long nextIncome;
    private @Nullable String lastHint;
    private long lastHintAt;

    public Crown(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "crown.yml");
        YamlConfiguration data = YamlConfiguration.loadConfiguration(file);
        String id = data.getString("holder");
        holder = id == null ? null : UUID.fromString(id);
        nextHint = data.getLong("next-hint");
        nextIncome = data.getLong("next-income");
        lastHint = data.getString("last-hint");
        lastHintAt = data.getLong("last-hint-at");
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 200L, 1200L);
    }

    /** Fortress Power: 1,000 per Heart level plus 1 per $100 in the Treasury. */
    public static long power(int level, double treasury) {
        return level * 1000L + (long) (treasury / 100);
    }

    public static long power(Heart heart) {
        return power(heart.level, heart.treasury);
    }

    public @Nullable UUID holder() {
        return holder;
    }

    /** Strongest first, one Heart per owner (their strongest), so a player with Hearts in several claims is listed once. */
    public List<Heart> ranking() {
        java.util.Set<UUID> seen = new java.util.HashSet<>();
        return plugin.hearts().store().all().stream().sorted(Comparator.comparingLong((Heart h) -> power(h)).reversed())
                .filter(h -> seen.add(h.owner)).toList();
    }

    private void tick() {
        List<Heart> ranking = ranking();
        UUID best = ranking.isEmpty() ? null : ranking.getFirst().owner;
        Heart current = holder == null ? null : plugin.hearts().store().of(holder);
        if (current != null && best != null && power(current) >= power(ranking.getFirst())) {
            best = holder; // a tie never takes the Crown away
        }
        boolean changed = false;
        if (best == null ? holder != null : !best.equals(holder)) {
            pass(best);
            changed = true;
        }
        if (holder != null) {
            plugin.seasons().add(holder, "reign", 1); // minutes, ticks are a minute apart
        }
        long now = System.currentTimeMillis();
        Heart crowned = holder == null ? null : plugin.hearts().store().of(holder);
        if (crowned != null && now >= nextIncome) {
            if (nextIncome > 0) {
                pay(crowned);
            }
            nextIncome = now + 3_600_000L;
            changed = true;
        }
        if (crowned != null && now >= nextHint) {
            if (nextHint > 0 && Bukkit.getOnlinePlayers().size() > 1) {
                hint(crowned);
            }
            nextHint = now + plugin.getConfig().getLong("crown.hint-minutes", 30) * 60_000L;
            changed = true;
        }
        plugin.citadel().board(board(ranking));
        if (changed) {
            save();
        }
    }

    private void pass(@Nullable UUID next) {
        if (holder != null) {
            lp(holder, "meta removesuffix " + SUFFIX_PRIORITY);
        }
        holder = next;
        nextHint = 0; // first hint one interval after crowning, not at once
        lastHint = null;
        nextIncome = 0;
        if (next == null) {
            return;
        }
        lp(next, "meta setsuffix " + SUFFIX_PRIORITY + " \"&6 👑\"");
        plugin.titles().award(next, Titles.Kind.CROWNED);
        String name = name(next);
        Bukkit.broadcast(MM.deserialize("<gold><b>👑 " + name + " now wears the Crown!</b></gold> <gray>Crack their Fortress Heart to take it."));
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(player, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.2f);
        }
    }

    private void pay(Heart heart) {
        double amount = plugin.getConfig().getDouble("crown.treasury-per-hour", 2500);
        heart.treasury += amount;
        plugin.hearts().markDirty();
        Player owner = Bukkit.getPlayer(heart.owner);
        if (owner != null) {
            owner.sendMessage(MM.deserialize("<gold>👑 The Crown paid " + plugin.hearts().format(amount) + " into your Heart's Treasury."));
        }
    }

    /** Once per hint period: the area (rounded to 250 blocks) where the Crown's Heart is. Nothing more precise, ever. */
    private void hint(Heart heart) {
        Location at = heart.location;
        lastHint = "around X " + String.format("%,d", area(at.getBlockX())) + ", Z " + String.format("%,d", area(at.getBlockZ()))
                + (at.getWorld().getEnvironment() == World.Environment.NORMAL ? "" : " in the " + at.getWorld().getName());
        lastHintAt = System.currentTimeMillis();
        Bukkit.broadcast(MM.deserialize("<gold>👑 Crown hunt:</gold> <yellow>" + name(heart.owner) + "'s</yellow> <gray>Heart is " + lastHint
                + " (give or take 125 blocks). Its Treasury holds <green>" + plugin.hearts().format(heart.treasury) + "</green>."));
    }

    /** Admin test menu: announce the King and their Heart's area right now. Doesn't move the regular schedule. */
    public String announceNow() {
        Heart crowned = holder == null ? null : plugin.hearts().store().of(holder);
        if (crowned == null) {
            return "Nobody wears the Crown yet (it goes to the strongest placed Heart within a minute).";
        }
        hint(crowned);
        save();
        return "Announced " + name(holder) + " as the King.";
    }

    /** Rounded to the nearest 250, so it narrows the search without giving the base away. */
    static long area(int coordinate) {
        return Math.round(coordinate / 250.0) * 250;
    }

    /** For /menu: the last announced area and when the next one comes, or null before the first hint. */
    public @Nullable String lastHint() {
        if (lastHint == null || holder == null) {
            return null;
        }
        long ago = (System.currentTimeMillis() - lastHintAt) / 60_000;
        long next = Math.max(0, (nextHint - System.currentTimeMillis()) / 60_000);
        return "Last seen " + lastHint + " (" + ago + " min ago), next in " + next + " min";
    }

    private String board(List<Heart> ranking) {
        StringBuilder text = new StringBuilder("<gold><b>👑 TOP FORTRESSES</b></gold>");
        if (ranking.isEmpty()) {
            return text.append("\n<gray>No Fortress Hearts yet.\n<gray>The first one placed takes the Crown!").toString();
        }
        for (int i = 0; i < Math.min(5, ranking.size()); i++) {
            Heart heart = ranking.get(i);
            text.append("\n").append(i == 0 ? "<gold>👑 " : "<yellow>#" + (i + 1) + " ").append("<white>").append(name(heart.owner))
                    .append(" <gray>· Heart ").append(FortressHearts.roman(heart.level)).append(" · <aqua>")
                    .append(String.format("%,d", power(heart))).append(" power");
        }
        return text.append("\n<gray>Crack the 👑 Heart to take the Crown").toString();
    }

    /** One line per top Heart, for the /menu button. */
    public List<String> summary() {
        List<Heart> ranking = ranking();
        if (ranking.isEmpty()) {
            return List.of("No Fortress Hearts yet:", "the first one placed takes it!");
        }
        return ranking.stream().limit(3).map(h -> (h.owner.equals(holder) ? "<gold>👑 " : "<gray>· ") + name(h.owner)
                + " <gray>(" + String.format("%,d", power(h)) + " power)").toList();
    }

    private static String name(UUID id) {
        String name = Bukkit.getOfflinePlayer(id).getName();
        return name == null ? "someone" : name;
    }

    private static void lp(UUID id, String args) {
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "lp user " + id + " " + args);
    }

    private void save() {
        YamlConfiguration data = new YamlConfiguration();
        data.set("holder", holder == null ? null : holder.toString());
        data.set("next-hint", nextHint);
        data.set("next-income", nextIncome);
        data.set("last-hint", lastHint);
        data.set("last-hint-at", lastHintAt);
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save crown.yml: " + exception.getMessage());
        }
    }
}
