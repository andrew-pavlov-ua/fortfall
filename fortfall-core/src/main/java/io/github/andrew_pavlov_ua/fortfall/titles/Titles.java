package io.github.andrew_pavlov_ua.fortfall.titles;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.menus.Menu;
import net.ess3.api.events.UserBalanceUpdateEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Titles earned by doing things (cracking a Heart, claiming a Star...). Unlocking one shows a big title on screen and
 * tells the server; the worn title is a LuckPerms suffix, so it shows in chat, tab and above the head.
 */
public final class Titles implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final int SUFFIX_PRIORITY = 100;

    /** Every title: its look and how to earn it (shown in the menu, so it also teaches the mechanics). */
    public enum Kind {
        HEARTBREAKER("<red>Heartbreaker", "Crack someone's Fortress Heart"),
        SERIAL_HEARTBREAKER("<dark_red>Serial Heartbreaker", "Crack 5 Fortress Hearts"),
        STARGAZER("<light_purple>Stargazer", "Claim a fallen Star"),
        STAR_HOARDER("<light_purple>Star Hoarder", "Claim 5 fallen Stars"),
        YOINKER("<gold>Yoinker", "Mine a spawner out of someone else's claim"),
        DEMOLITIONIST("<red>Demolitionist", "Destroy Reinforced Obsidian with a charge"),
        LANDLORD("<green>Landlord", "Place your Fortress Heart"),
        FORTRESS_LORD("<gold>Fortress Lord", "Upgrade your Heart to level V"),
        UNBREAKABLE("<aqua>Unbreakable", "Survive an attempt to crack your Heart"),
        SQUAD_LEADER("<green>Squad Leader", "Have 3 friends"),
        TYCOON("<yellow>Tycoon", "Have $1,000,000"),
        FIRST_BLOOD("<dark_red>First Blood", "Kill another player"),
        CROWNED("<gold>Crowned", "Wear the Crown: own the strongest Fortress Heart"),
        MONARCH("<gold>Monarch", "Win a Season: longest Crown reign of the month"),
        WARLORD("<red>Warlord", "Win a Season: most Hearts cracked in a month"),
        STAR_LORD("<light_purple>Star Lord", "Win a Season: most Stars claimed in a month"),
        LOYAL("<green>Loyal", "Vote for the server 30 days in a row"),
        TOP_VOTER("<aqua>Top Voter", "Be one of the month's top 3 voters"),
        SUPPORTER("<light_purple>Supporter", "Support the server in the store (/store)");

        public final String display;
        public final String how;

        Kind(String display, String how) {
            this.display = display;
            this.how = how;
        }
    }

    private final FortfallPlugin plugin;
    private final File file;
    private final Map<UUID, Set<Kind>> earned = new HashMap<>();
    private final Map<UUID, Kind> worn = new HashMap<>();
    private final Map<UUID, Map<String, Integer>> stats = new HashMap<>();

    public Titles(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "titles.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (String key : yaml.getKeys(false)) {
            UUID id = UUID.fromString(key);
            ConfigurationSection s = yaml.getConfigurationSection(key);
            Set<Kind> set = new LinkedHashSet<>();
            s.getStringList("earned").forEach(name -> set.add(Kind.valueOf(name)));
            earned.put(id, set);
            if (s.isString("worn")) {
                worn.put(id, Kind.valueOf(s.getString("worn")));
            }
            ConfigurationSection counts = s.getConfigurationSection("stats");
            if (counts != null) {
                Map<String, Integer> map = new HashMap<>();
                counts.getKeys(false).forEach(stat -> map.put(stat, counts.getInt(stat)));
                stats.put(id, map);
            }
        }
    }

    /** Counts an action and awards the titles it unlocks, e.g. count(id, "stars", STARGAZER, 1, STAR_HOARDER, 5). */
    public void count(UUID player, String stat, Object... thresholds) {
        int value = stats.computeIfAbsent(player, id -> new HashMap<>()).merge(stat, 1, Integer::sum);
        if (plugin.seasons() != null) {
            plugin.seasons().add(player, stat, 1);
        }
        for (int i = 0; i < thresholds.length; i += 2) {
            if (value >= (Integer) thresholds[i + 1]) {
                award(player, (Kind) thresholds[i]);
            }
        }
        save();
    }

    public void award(UUID playerId, Kind kind) {
        Set<Kind> mine = earned.computeIfAbsent(playerId, id -> new LinkedHashSet<>());
        if (!mine.add(kind)) {
            return;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player != null) {
            player.showTitle(Title.title(MM.deserialize("<gold><b>🏆 " + kind.display), MM.deserialize("<gray>New title unlocked! /menu → Titles")));
            player.playSound(player, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.2f);
            plugin.getServer().broadcast(MM.deserialize("<gold>🏆 " + player.getName() + " earned the title </gold>" + kind.display
                    + " <gray>(" + kind.how.toLowerCase() + ")"));
            if (!worn.containsKey(playerId)) {
                wear(player, kind);
            }
        }
        save();
    }

    /** A counted stat ("hearts", "stars", ...), 0 if never counted. */
    public int stat(UUID player, String stat) {
        return stats.getOrDefault(player, Map.of()).getOrDefault(stat, 0);
    }

    public int earnedCount(UUID player) {
        return earned.getOrDefault(player, Set.of()).size();
    }

    public boolean has(UUID player, Kind kind) {
        return earned.getOrDefault(player, Set.of()).contains(kind);
    }

    public @Nullable Kind worn(UUID player) {
        return worn.get(player);
    }

    /** null takes the title off. */
    public void wear(Player player, @Nullable Kind kind) {
        String id = player.getUniqueId().toString();
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "lp user " + id + " meta removesuffix " + SUFFIX_PRIORITY);
        if (kind == null) {
            worn.remove(player.getUniqueId());
        } else {
            String legacy = LegacyComponentSerializer.legacyAmpersand().serialize(MM.deserialize(kind.display));
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "lp user " + id + " meta setsuffix " + SUFFIX_PRIORITY + " \"&8 [" + legacy + "&8]\"");
            worn.put(player.getUniqueId(), kind);
        }
        save();
    }

    public void openMenu(Player player) {
        Kind[] kinds = Kind.values();
        Menu menu = new Menu(kinds.length + 9, MM.deserialize("<dark_gray>Titles"));
        for (int i = 0; i < kinds.length; i++) {
            Kind kind = kinds[i];
            boolean got = has(player.getUniqueId(), kind);
            boolean wearing = kind == worn(player.getUniqueId());
            var icon = Menu.item(got ? Material.NAME_TAG : Material.GRAY_DYE, got ? kind.display : "<dark_gray>??? " + kind.display,
                    "How: <white>" + kind.how, "", got ? (wearing ? "<green>✔ Wearing" : "<yellow>Click to wear") : "<red>Locked");
            icon.editMeta(meta -> meta.setEnchantmentGlintOverride(wearing));
            menu.set(i, icon, p -> {
                if (has(p.getUniqueId(), kind)) {
                    wear(p, kind);
                    p.sendMessage(MM.deserialize("<gray>You now wear </gray>" + kind.display + "<gray>."));
                    openMenu(p);
                }
            });
        }
        menu.set(menu.getInventory().getSize() - 5, Menu.item(Material.BARRIER, "<red>Take title off"), p -> {
            wear(p, null);
            openMenu(p);
        });
        menu.back(p -> io.github.andrew_pavlov_ua.fortfall.menus.MainMenu.open(plugin, p));
        player.openInventory(menu.getInventory());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBalance(UserBalanceUpdateEvent event) {
        if (event.getPlayer() != null && event.getNewBalance().compareTo(BigDecimal.valueOf(1_000_000)) >= 0) {
            UUID id = event.getPlayer().getUniqueId();
            // Vault deposits from async plugins (store, votes) fire this off the main thread; award() runs commands
            Bukkit.getScheduler().runTask(plugin, () -> award(id, Kind.TYCOON));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Player killer = event.getPlayer().getKiller();
        if (killer != null && killer != event.getPlayer()) {
            award(killer.getUniqueId(), Kind.FIRST_BLOOD);
        }
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (UUID id : earned.keySet()) {
            ConfigurationSection s = yaml.createSection(id.toString());
            s.set("earned", earned.get(id).stream().map(Enum::name).toList());
            if (worn.containsKey(id)) {
                s.set("worn", worn.get(id).name());
            }
            stats.getOrDefault(id, Map.of()).forEach((stat, value) -> s.set("stats." + stat, value));
        }
        stats.forEach((id, map) -> {
            if (!earned.containsKey(id)) {
                map.forEach((stat, value) -> yaml.set(id + ".stats." + stat, value));
            }
        });
        try {
            yaml.save(file);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not save titles.yml", exception);
        }
    }
}
