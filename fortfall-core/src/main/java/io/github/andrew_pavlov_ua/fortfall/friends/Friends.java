package io.github.andrew_pavlov_ua.fortfall.friends;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.ClaimPermission;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import me.ryanhamshire.GriefPrevention.events.ClaimCreatedEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.stream.Stream;

/**
 * Mutual friends (/friend): request + accept, no damage between friends, each other's claims trusted
 * (build, containers, doors), and a note when a friend joins. Stored in friends.yml.
 */
public final class Friends implements Listener, BasicCommand {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final long REQUEST_MILLIS = 120_000;
    private static final String USAGE = "<gray>/friend add|accept|deny|remove <player>, /friend list";

    private final JavaPlugin plugin;
    private final File file;
    private final Map<UUID, Set<UUID>> friends = new HashMap<>();
    private final Map<UUID, Map<UUID, Long>> requests = new HashMap<>(); // target -> requester -> expiry
    private java.util.function.Function<UUID, Set<UUID>> clanmates = id -> Set.of();

    public Friends(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "friends.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (String key : yaml.getKeys(false)) {
            friends.put(UUID.fromString(key), new HashSet<>(yaml.getStringList(key).stream().map(UUID::fromString).toList()));
        }
    }

    @Override
    public void execute(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        if (!(stack.getExecutor() instanceof Player player)) {
            stack.getSender().sendPlainMessage("Players only.");
            return;
        }
        String action = args.length == 0 ? "list" : args[0].toLowerCase(Locale.ROOT);
        if (action.equals("list")) {
            list(player);
            return;
        }
        if (args.length < 2) {
            player.sendMessage(MM.deserialize(USAGE));
            return;
        }
        switch (action) {
            case "add" -> add(player, args[1]);
            case "accept" -> answer(player, args[1], true);
            case "deny" -> answer(player, args[1], false);
            case "remove" -> remove(player, args[1]);
            default -> player.sendMessage(MM.deserialize(USAGE));
        }
    }

    @Override
    public @NotNull Collection<String> suggest(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        if (args.length <= 1) {
            return Stream.of("add", "accept", "deny", "remove", "list").filter(s -> s.startsWith(args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && stack.getExecutor() instanceof Player player) {
            String typed = args[1].toLowerCase(Locale.ROOT);
            Stream<String> names = switch (args[0].toLowerCase(Locale.ROOT)) {
                case "remove" -> of(player.getUniqueId()).stream().map(id -> Bukkit.getOfflinePlayer(id).getName()).filter(Objects::nonNull);
                case "accept", "deny" -> requests.getOrDefault(player.getUniqueId(), Map.of()).keySet().stream()
                        .map(id -> Bukkit.getOfflinePlayer(id).getName()).filter(Objects::nonNull);
                default -> Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(n -> !n.equals(player.getName()));
            };
            return names.filter(n -> n.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
        }
        return List.of();
    }

    private void add(Player player, String name) {
        Player target = Bukkit.getPlayerExact(name);
        if (target == null || target == player) {
            player.sendMessage(MM.deserialize(target == null ? "<red>That player must be online." : "<red>You can't befriend yourself."));
            return;
        }
        if (of(player.getUniqueId()).contains(target.getUniqueId())) {
            player.sendMessage(MM.deserialize("<gray>You are already friends with " + target.getName() + "."));
            return;
        }
        if (pending(player.getUniqueId(), target.getUniqueId())) {
            answer(player, target.getName(), true); // they asked first
            return;
        }
        if (full(player) || full(target)) {
            player.sendMessage(MM.deserialize("<red>Friend limit reached (" + max() + ")."));
            return;
        }
        requests.computeIfAbsent(target.getUniqueId(), id -> new HashMap<>()).put(player.getUniqueId(), System.currentTimeMillis() + REQUEST_MILLIS);
        player.sendMessage(MM.deserialize("<green>Friend request sent to " + target.getName() + "."));
        target.sendMessage(MM.deserialize("<yellow>" + player.getName() + " wants to be your friend (shared claims, no friendly fire). "
                + "<green><click:run_command:'/friend accept " + player.getName() + "'>[Accept]</click></green> "
                + "<red><click:run_command:'/friend deny " + player.getName() + "'>[Deny]</click>"));
    }

    private void answer(Player player, String name, boolean accept) {
        OfflinePlayer requester = Bukkit.getOfflinePlayerIfCached(name);
        if (requester == null || !pending(player.getUniqueId(), requester.getUniqueId())) {
            player.sendMessage(MM.deserialize("<red>No friend request from " + name + "."));
            return;
        }
        requests.get(player.getUniqueId()).remove(requester.getUniqueId());
        Player online = requester.getPlayer();
        if (!accept) {
            player.sendMessage(MM.deserialize("<gray>Request denied."));
            if (online != null) {
                online.sendMessage(MM.deserialize("<gray>" + player.getName() + " denied your friend request."));
            }
            return;
        }
        if (full(player) || full(requester)) {
            player.sendMessage(MM.deserialize("<red>Friend limit reached (" + max() + ")."));
            return;
        }
        link(player.getUniqueId(), requester.getUniqueId(), true);
        player.sendMessage(MM.deserialize("<green>You and " + requester.getName() + " are now friends. You can build in each other's claims."));
        if (online != null) {
            online.sendMessage(MM.deserialize("<green>" + player.getName() + " accepted your friend request."));
        }
    }

    private void remove(Player player, String name) {
        UUID friend = of(player.getUniqueId()).stream()
                .filter(id -> name.equalsIgnoreCase(Bukkit.getOfflinePlayer(id).getName())).findFirst().orElse(null);
        if (friend == null) {
            player.sendMessage(MM.deserialize("<red>" + name + " is not your friend."));
            return;
        }
        link(player.getUniqueId(), friend, false);
        player.sendMessage(MM.deserialize("<gray>Removed " + MM.escapeTags(name) + " from your friends"
                + (clanmates.apply(player.getUniqueId()).contains(friend) ? " (still your clanmate, so still trusted)." : " and your claims.")));
        Player online = Bukkit.getPlayer(friend);
        if (online != null) {
            online.sendMessage(MM.deserialize("<gray>" + player.getName() + " removed you as a friend."));
        }
    }

    private void list(Player player) {
        Set<UUID> mine = of(player.getUniqueId());
        if (mine.isEmpty()) {
            player.sendMessage(MM.deserialize("<gray>No friends yet. <yellow>/friend add <player>"));
            return;
        }
        StringBuilder line = new StringBuilder("<gold>Friends (" + mine.size() + "/" + max() + "):");
        for (UUID id : mine) {
            OfflinePlayer friend = Bukkit.getOfflinePlayer(id);
            line.append(friend.isOnline() ? " <green>● " : " <gray>○ ").append(friend.getName());
        }
        player.sendMessage(MM.deserialize(line.toString()));
    }

    /** Befriends or unfriends both ways and grants or drops trust on all their claims. */
    private void link(UUID a, UUID b, boolean friendsNow) {
        if (friendsNow) {
            friends.computeIfAbsent(a, id -> new HashSet<>()).add(b);
            friends.computeIfAbsent(b, id -> new HashSet<>()).add(a);
        } else {
            of(a).remove(b);
            of(b).remove(a);
        }
        if (friendsNow || !clanmates.apply(a).contains(b)) { // clanmates keep their access after unfriending
            trust(a, b, friendsNow);
            trust(b, a, friendsNow);
        }
        if (friendsNow && plugin instanceof io.github.andrew_pavlov_ua.fortfall.FortfallPlugin fortfall) {
            for (UUID id : List.of(a, b)) {
                if (of(id).size() >= 3) {
                    fortfall.titles().award(id, io.github.andrew_pavlov_ua.fortfall.titles.Titles.Kind.SQUAD_LEADER);
                }
            }
        }
        save();
    }

    /** Clans plug in here: clanmates count as allies everywhere friends do. */
    public void clanmates(java.util.function.Function<UUID, Set<UUID>> source) {
        this.clanmates = source;
    }

    /** Friends plus clanmates: no friendly fire, shared claims, Heart resonance, no bounties on each other. */
    public Set<UUID> allies(UUID player) {
        Set<UUID> all = new HashSet<>(of(player));
        all.addAll(clanmates.apply(player));
        return all;
    }

    public static void trust(UUID owner, UUID friend, boolean grant) {
        for (Claim claim : GriefPrevention.instance.dataStore.getPlayerData(owner).getClaims()) {
            if (grant) {
                claim.setPermission(friend.toString(), ClaimPermission.Build);
            } else {
                claim.dropPermission(friend.toString());
            }
            GriefPrevention.instance.dataStore.saveClaim(claim);
        }
    }

    /** New claims include the owner's friends too (after GP has stored the claim). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClaimCreated(ClaimCreatedEvent event) {
        Claim claim = event.getClaim();
        UUID owner = claim.getOwnerID();
        if (owner == null || allies(owner).isEmpty()) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            allies(owner).forEach(friend -> claim.setPermission(friend.toString(), ClaimPermission.Build));
            GriefPrevention.instance.dataStore.saveClaim(claim);
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        Player attacker = event.getDamager() instanceof Player p ? p
                : event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player p ? p : null;
        if (attacker != null && event.getEntity() instanceof Player victim && attacker != victim
                && allies(attacker.getUniqueId()).contains(victim.getUniqueId())) {
            event.setCancelled(true);
            attacker.sendActionBar(MM.deserialize("<gray>" + victim.getName() + " is your ally."));
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        for (UUID id : of(player.getUniqueId())) {
            Player friend = Bukkit.getPlayer(id);
            if (friend != null) {
                friend.sendMessage(MM.deserialize("<green>● Your friend " + player.getName() + " joined."));
            }
        }
    }

    /** For the friends menu. */
    public Set<UUID> friendsOf(UUID player) {
        return Set.copyOf(of(player));
    }

    /** Players with a live friend request to this player. */
    public List<UUID> requestsFor(UUID player) {
        return requests.getOrDefault(player, Map.of()).keySet().stream().filter(requester -> pending(player, requester)).toList();
    }

    public int max() {
        return plugin.getConfig().getInt("friends.max", 10);
    }

    private Set<UUID> of(UUID player) {
        return friends.getOrDefault(player, new HashSet<>());
    }

    private boolean pending(UUID target, UUID requester) {
        Long expiry = requests.getOrDefault(target, Map.of()).get(requester);
        return expiry != null && expiry > System.currentTimeMillis();
    }

    private boolean full(@Nullable OfflinePlayer player) {
        return player != null && of(player.getUniqueId()).size() >= max();
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        friends.forEach((id, set) -> {
            if (!set.isEmpty()) {
                yaml.set(id.toString(), set.stream().map(UUID::toString).toList());
            }
        });
        try {
            yaml.save(file);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not save friends.yml", exception);
        }
    }
}
