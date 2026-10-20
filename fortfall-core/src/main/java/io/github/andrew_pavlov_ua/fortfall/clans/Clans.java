package io.github.andrew_pavlov_ua.fortfall.clans;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.crown.Crown;
import io.github.andrew_pavlov_ua.fortfall.friends.Friends;
import io.github.andrew_pavlov_ua.fortfall.menus.MainMenu;
import io.github.andrew_pavlov_ua.fortfall.menus.Menu;
import io.github.andrew_pavlov_ua.fortfall.menus.TextPrompt;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Clans: a leader and up to {@code clans.max-members} members under a [TAG]. Clanmates are allies everywhere friends
 * are (no friendly fire, trusted in each other's claims, their Hearts resonate, no bounties on each other), share a
 * clan chat, and compete on the TOP CLANS board (sum of their Hearts' power). Creating one costs money (a sink).
 */
public final class Clans implements Listener, BasicCommand {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final Pattern TAG = Pattern.compile("[A-Za-z0-9]{2,5}");
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9 ]{3,20}");
    private static final int PREFIX_PRIORITY = 10; // own prefix, stacked before the rank's (LuckPerms meta-formatting)
    private static final long INVITE_MILLIS = 300_000;

    /** A clan; members include the leader. */
    public static final class Clan {
        String tag;
        String name;
        UUID leader;
        UUID founder;  // who paid for it: gets the money back if staff delete the clan
        double paid;
        final Set<UUID> members = new LinkedHashSet<>();

        Clan(String tag, String name, UUID leader) {
            this.tag = tag;
            this.name = name;
            this.leader = leader;
            this.founder = leader;
            members.add(leader);
        }

        public String tag() {
            return tag;
        }

        public String name() {
            return name;
        }
    }

    private final FortfallPlugin plugin;
    private final File file;
    private final Map<String, Clan> clans = new ConcurrentHashMap<>();       // by lower-case tag
    private final Map<UUID, Clan> memberOf = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, Long>> invites = new ConcurrentHashMap<>(); // player -> tag -> expiry
    private final Set<UUID> chatMode = ConcurrentHashMap.newKeySet();

    public Clans(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "clans.yml");
        YamlConfiguration data = YamlConfiguration.loadConfiguration(file);
        for (String key : data.getKeys(false)) {
            ConfigurationSection section = data.getConfigurationSection(key);
            Clan clan = new Clan(section.getString("tag", key), section.getString("name", key), UUID.fromString(section.getString("leader")));
            clan.founder = UUID.fromString(section.getString("founder", section.getString("leader")));
            clan.paid = section.getDouble("paid", plugin.getConfig().getDouble("clans.create-cost", 10000)); // older clans paid the cost of the time
            section.getStringList("members").forEach(id -> clan.members.add(UUID.fromString(id)));
            clans.put(key, clan);
            clan.members.forEach(id -> memberOf.put(id, clan));
        }
        plugin.friends().clanmates(this::matesOf);
    }

    // ---------------------------------------------------------------- queries

    public @Nullable Clan of(UUID player) {
        return memberOf.get(player);
    }

    /** Fellow members, not including the player. */
    public Set<UUID> matesOf(UUID player) {
        Clan clan = memberOf.get(player);
        if (clan == null) {
            return Set.of();
        }
        Set<UUID> mates = new LinkedHashSet<>(clan.members);
        mates.remove(player);
        return mates;
    }

    /** Sum of the members' Fortress Heart power. */
    public long power(Clan clan) {
        return clan.members.stream().map(id -> plugin.hearts().store().of(id)).filter(java.util.Objects::nonNull).mapToLong(Crown::power).sum();
    }

    public List<Clan> ranking() {
        return clans.values().stream().sorted(Comparator.comparingLong(this::power).reversed()).toList();
    }

    static @Nullable String cleanTag(String raw) {
        String tag = raw.trim();
        return TAG.matcher(tag).matches() ? tag.toUpperCase(Locale.ROOT) : null;
    }

    static @Nullable String cleanName(String raw) {
        String name = raw.trim().replaceAll(" +", " ");
        return NAME.matcher(name).matches() ? name : null;
    }

    int maxMembers() {
        return plugin.getConfig().getInt("clans.max-members", 8);
    }

    // ---------------------------------------------------------------- actions

    void create(Player player, String rawTag, String rawName) {
        String tag = cleanTag(rawTag);
        String name = cleanName(rawName);
        double cost = plugin.getConfig().getDouble("clans.create-cost", 10000);
        Economy economy = plugin.economy();
        String error = null;
        if (memberOf.containsKey(player.getUniqueId())) {
            error = "You're already in a clan. Leave it first.";
        } else if (tag == null) {
            error = "The tag is 2-5 letters or numbers, like FF or WAR.";
        } else if (name == null) {
            error = "The name is 3-20 letters, numbers or spaces.";
        } else if (clans.containsKey(tag.toLowerCase(Locale.ROOT))
                || clans.values().stream().anyMatch(c -> c.name.equalsIgnoreCase(name))) {
            error = "That tag or name is taken.";
        } else if (economy == null || !economy.has(player, cost) || !economy.withdrawPlayer(player, cost).transactionSuccess()) {
            error = "Creating a clan costs " + (economy == null ? cost : economy.format(cost)) + ".";
        }
        if (error != null) {
            player.sendMessage(MM.deserialize("<red>" + error));
            return;
        }
        Clan clan = new Clan(tag, name, player.getUniqueId());
        clan.paid = cost;
        clans.put(tag.toLowerCase(Locale.ROOT), clan);
        memberOf.put(player.getUniqueId(), clan);
        prefix(player.getUniqueId(), clan);
        save();
        Bukkit.broadcast(MM.deserialize("<gold>⚔ " + player.getName() + " founded the clan <yellow>[" + tag + "] " + name + "</yellow>!"));
        player.playSound(player, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.2f);
    }

    void invite(Player from, @Nullable OfflinePlayer target) {
        Clan clan = memberOf.get(from.getUniqueId());
        String error = null;
        if (clan == null) {
            error = "You're not in a clan.";
        } else if (target == null || target.getName() == null) {
            error = "No player with that name has played here.";
        } else if (memberOf.containsKey(target.getUniqueId())) {
            error = target.getName() + " is already in a clan.";
        } else if (clan.members.size() >= maxMembers()) {
            error = "Your clan is full (" + maxMembers() + " members).";
        }
        if (error != null) {
            from.sendMessage(MM.deserialize("<red>" + error));
            return;
        }
        invites.computeIfAbsent(target.getUniqueId(), k -> new ConcurrentHashMap<>()).put(clan.tag.toLowerCase(Locale.ROOT), System.currentTimeMillis() + INVITE_MILLIS);
        from.sendMessage(MM.deserialize("<green>Invited " + target.getName() + " to [" + clan.tag + "]. The invite lasts 5 minutes."));
        Player online = target.getPlayer();
        if (online != null) {
            online.sendMessage(MM.deserialize("<gold>⚔ " + from.getName() + " invited you to <yellow>[" + clan.tag + "] " + clan.name
                    + "</yellow>. <green><click:run_command:'/clan accept " + clan.tag + "'>[Click to join]</click></green> <gray>or open /clan"));
            online.playSound(online, Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.4f);
        }
    }

    List<Clan> invitesFor(UUID player) {
        long now = System.currentTimeMillis();
        return invites.getOrDefault(player, Map.of()).entrySet().stream().filter(e -> e.getValue() > now)
                .map(e -> clans.get(e.getKey())).filter(java.util.Objects::nonNull).toList();
    }

    void accept(Player player, @Nullable String rawTag) {
        List<Clan> open = invitesFor(player.getUniqueId());
        Clan clan = rawTag == null ? (open.size() == 1 ? open.getFirst() : null)
                : open.stream().filter(c -> c.tag.equalsIgnoreCase(rawTag)).findFirst().orElse(null);
        if (memberOf.containsKey(player.getUniqueId())) {
            player.sendMessage(MM.deserialize("<red>You're already in a clan."));
            return;
        }
        if (clan == null) {
            player.sendMessage(MM.deserialize("<red>No invite from that clan (invites last 5 minutes)."));
            return;
        }
        if (clan.members.size() >= maxMembers()) {
            player.sendMessage(MM.deserialize("<red>That clan is full."));
            return;
        }
        invites.remove(player.getUniqueId());
        for (UUID mate : clan.members) {
            Friends.trust(mate, player.getUniqueId(), true);
            Friends.trust(player.getUniqueId(), mate, true);
        }
        clan.members.add(player.getUniqueId());
        memberOf.put(player.getUniqueId(), clan);
        prefix(player.getUniqueId(), clan);
        save();
        tell(clan, "<green>" + player.getName() + " joined the clan!");
    }

    /** Leaving (or being kicked): access to clanmates' claims goes, unless they are also friends. */
    void remove(Clan clan, UUID member, String why) {
        clan.members.remove(member);
        memberOf.remove(member);
        chatMode.remove(member);
        Set<UUID> friends = plugin.friends().friendsOf(member);
        for (UUID mate : clan.members) {
            if (!friends.contains(mate)) {
                Friends.trust(mate, member, false);
                Friends.trust(member, mate, false);
            }
        }
        unprefix(member);
        OfflinePlayer gone = Bukkit.getOfflinePlayer(member);
        if (clan.members.isEmpty()) {
            clans.remove(clan.tag.toLowerCase(Locale.ROOT));
            Bukkit.broadcast(MM.deserialize("<gray>The clan [" + clan.tag + "] " + clan.name + " is no more."));
        } else {
            if (clan.leader.equals(member)) {
                clan.leader = clan.members.iterator().next(); // the longest-standing member takes over
                tell(clan, "<yellow>" + Bukkit.getOfflinePlayer(clan.leader).getName() + " now leads the clan.");
            }
            tell(clan, "<gray>" + gone.getName() + " " + why + ".");
        }
        if (gone.getPlayer() != null) {
            gone.getPlayer().sendMessage(MM.deserialize("<gray>You are no longer in [" + clan.tag + "]."));
        }
        save();
    }

    void disband(Player leader) {
        Clan clan = memberOf.get(leader.getUniqueId());
        if (clan == null || !clan.leader.equals(leader.getUniqueId())) {
            leader.sendMessage(MM.deserialize("<red>Only the clan leader can disband it."));
            return;
        }
        for (UUID member : List.copyOf(clan.members)) {
            remove(clan, member, "left as the clan disbanded");
        }
    }

    void kick(Player leader, @Nullable OfflinePlayer target) {
        Clan clan = memberOf.get(leader.getUniqueId());
        if (clan == null || !clan.leader.equals(leader.getUniqueId())) {
            leader.sendMessage(MM.deserialize("<red>Only the clan leader can kick."));
        } else if (target == null || !clan.members.contains(target.getUniqueId()) || target.getUniqueId().equals(leader.getUniqueId())) {
            leader.sendMessage(MM.deserialize("<red>That player isn't in your clan."));
        } else {
            remove(clan, target.getUniqueId(), "was kicked");
        }
    }

    void chat(Player player, String message) {
        Clan clan = memberOf.get(player.getUniqueId());
        if (clan == null) {
            player.sendMessage(MM.deserialize("<red>You're not in a clan."));
            return;
        }
        tell(clan, "<white>" + player.getName() + "<gray>: <white>" + MM.escapeTags(message));
    }

    // ---------------------------------------------------------------- staff moderation (admin menu)

    /** Every clan, for staff: click one to rename it, change its tag or delete it. */
    public void moderate(Player admin) {
        List<Clan> all = clans.values().stream().sorted(Comparator.comparing(c -> c.tag)).toList();
        Menu menu = new Menu(54, MM.deserialize("<dark_red>Admin: clans (" + all.size() + ")"));
        // shortcut: shows the first 45 clans, add pages once there are more
        for (int i = 0; i < Math.min(45, all.size()); i++) {
            Clan clan = all.get(i);
            menu.set(i, Menu.item(Material.BLUE_BANNER, "<white>[" + clan.tag + "] " + clan.name,
                    "Leader: " + Bukkit.getOfflinePlayer(clan.leader).getName(), "Members: " + clan.members.size(),
                    "Founded by " + Bukkit.getOfflinePlayer(clan.founder).getName(), "<yellow>Click to moderate"), p -> moderate(p, clan));
        }
        if (all.isEmpty()) {
            menu.set(22, Menu.item(Material.PAPER, "<gray>No clans yet"), p -> {});
        }
        menu.back(p -> io.github.andrew_pavlov_ua.fortfall.menus.AdminMenu.open(plugin, p));
        admin.openInventory(menu.getInventory());
    }

    private void moderate(Player admin, Clan clan) {
        Economy economy = plugin.economy();
        String refund = economy == null ? String.valueOf(clan.paid) : economy.format(clan.paid);
        Menu menu = new Menu(27, MM.deserialize("<dark_red>Admin: [" + clan.tag + "] " + clan.name));
        menu.set(11, Menu.item(Material.NAME_TAG, "<yellow><b>Rename", "Now: " + clan.name, "3-20 letters, numbers or spaces"),
                p -> TextPrompt.ask(plugin, p, "Rename [" + clan.tag + "]", "The new clan name.", "Name", clan.name, name -> {
                    p.sendMessage(MM.deserialize(rename(clan, name)));
                    moderate(p, clan);
                }));
        menu.set(13, Menu.item(Material.OAK_SIGN, "<yellow><b>Change tag", "Now: [" + clan.tag + "]", "2-5 letters or numbers"),
                p -> TextPrompt.ask(plugin, p, "New tag for " + clan.name, "Shown in chat like [WAR].", "Tag", clan.tag, tag -> {
                    p.sendMessage(MM.deserialize(retag(clan, tag)));
                    moderate(p, clan);
                }));
        menu.set(15, Menu.item(Material.LAVA_BUCKET, "<red><b>Delete clan", "Removes every member.",
                        refund + " goes back to " + Bukkit.getOfflinePlayer(clan.founder).getName() + ",", "who paid to found it.", "<red>Asks to confirm first"),
                p -> MainMenu.confirm(plugin, p, "Delete [" + clan.tag + "]?", q -> {
                    q.closeInventory();
                    q.sendMessage(MM.deserialize(delete(clan)));
                }, q -> moderate(q, clan)));
        menu.back(this::moderate);
        admin.openInventory(menu.getInventory());
    }

    String rename(Clan clan, String rawName) {
        String name = cleanName(rawName);
        if (name == null) {
            return "<red>The name is 3-20 letters, numbers or spaces.";
        }
        if (clans.values().stream().anyMatch(c -> c != clan && c.name.equalsIgnoreCase(name))) {
            return "<red>Another clan has that name.";
        }
        clan.name = name;
        save();
        tell(clan, "<yellow>Staff renamed the clan to " + name + ".");
        return "<green>Renamed [" + clan.tag + "] to " + name + ".";
    }

    String retag(Clan clan, String rawTag) {
        String tag = cleanTag(rawTag);
        if (tag == null) {
            return "<red>The tag is 2-5 letters or numbers.";
        }
        Clan taken = clans.get(tag.toLowerCase(Locale.ROOT));
        if (taken != null && taken != clan) {
            return "<red>Another clan has that tag.";
        }
        clans.remove(clan.tag.toLowerCase(Locale.ROOT));
        clan.tag = tag;
        clans.put(tag.toLowerCase(Locale.ROOT), clan);
        clan.members.forEach(member -> prefix(member, clan));
        save();
        tell(clan, "<yellow>Staff changed the clan tag to [" + tag + "].");
        return "<green>The clan's tag is now [" + tag + "].";
    }

    /** Staff delete: every member leaves and the founder gets back what they paid. */
    String delete(Clan clan) {
        if (!clans.containsValue(clan)) {
            return "<red>That clan is already gone.";
        }
        tell(clan, "<red>Staff deleted the clan.");
        OfflinePlayer founder = Bukkit.getOfflinePlayer(clan.founder);
        Economy economy = plugin.economy();
        boolean refunded = economy != null && clan.paid > 0 && economy.depositPlayer(founder, clan.paid).transactionSuccess();
        for (UUID member : List.copyOf(clan.members)) {
            remove(clan, member, "left as staff deleted the clan");
        }
        clans.remove(clan.tag.toLowerCase(Locale.ROOT));
        save();
        String money = economy == null ? String.valueOf(clan.paid) : economy.format(clan.paid);
        if (refunded && founder.getPlayer() != null) {
            founder.getPlayer().sendMessage(MM.deserialize("<yellow>Staff deleted your clan [" + clan.tag + "]. You got your " + money + " back."));
        }
        return refunded ? "<green>Deleted [" + clan.tag + "] and gave " + money + " back to " + founder.getName() + "."
                : "<yellow>Deleted [" + clan.tag + "]. No money went back (nothing paid, or no economy).";
    }

    private void tell(Clan clan, String message) {
        for (UUID id : clan.members) {
            Player online = Bukkit.getPlayer(id);
            if (online != null) {
                online.sendMessage(MM.deserialize("<dark_aqua>[" + clan.tag + "] </dark_aqua>" + message));
            }
        }
    }

    private static void prefix(UUID player, Clan clan) {
        lp(player, "meta removeprefix " + PREFIX_PRIORITY);
        lp(player, "meta setprefix " + PREFIX_PRIORITY + " \"&8[&3" + clan.tag + "&8]\"");
    }

    private static void unprefix(UUID player) {
        lp(player, "meta removeprefix " + PREFIX_PRIORITY);
    }

    private static void lp(UUID player, String args) {
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "lp user " + player + " " + args);
    }

    /** Clan chat mode: everything you type goes to your clan only. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (chatMode.contains(player.getUniqueId()) && memberOf.containsKey(player.getUniqueId())) {
            event.setCancelled(true);
            String text = PlainTextComponentSerializer.plainText().serialize(event.message());
            Bukkit.getScheduler().runTask(plugin, () -> chat(player, text));
        }
    }

    // ---------------------------------------------------------------- command

    @Override
    public void execute(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        if (!(stack.getExecutor() instanceof Player player)) {
            stack.getSender().sendPlainMessage("Players only.");
            return;
        }
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "" -> open(player);
            case "create" -> {
                if (args.length < 3) {
                    player.sendMessage(MM.deserialize("<gray>/clan create <tag> <name>, e.g. /clan create WAR War Hounds"));
                } else {
                    create(player, args[1], String.join(" ", java.util.Arrays.copyOfRange(args, 2, args.length)));
                }
            }
            case "invite" -> invite(player, args.length < 2 ? null : Bukkit.getOfflinePlayerIfCached(args[1]));
            case "accept", "join" -> accept(player, args.length < 2 ? null : args[1]);
            case "leave" -> {
                Clan clan = memberOf.get(player.getUniqueId());
                if (clan == null) {
                    player.sendMessage(MM.deserialize("<red>You're not in a clan."));
                } else {
                    remove(clan, player.getUniqueId(), "left");
                }
            }
            case "kick" -> kick(player, args.length < 2 ? null : Bukkit.getOfflinePlayerIfCached(args[1]));
            case "disband" -> disband(player);
            case "chat", "c" -> {
                if (args.length >= 2) {
                    chat(player, String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
                } else {
                    toggleChat(player);
                }
            }
            case "top" -> top(player);
            default -> player.sendMessage(MM.deserialize("<gray>/clan · create <tag> <name> · invite <player> · accept [tag] · leave · kick <player> · disband · chat [message] · top"));
        }
    }

    @Override
    public @NotNull Collection<String> suggest(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        if (args.length <= 1) {
            return List.of("create", "invite", "accept", "leave", "kick", "disband", "chat", "top");
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("invite") || args[0].equalsIgnoreCase("kick"))) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        }
        return List.of();
    }

    void toggleChat(Player player) {
        if (!memberOf.containsKey(player.getUniqueId())) {
            player.sendMessage(MM.deserialize("<red>You're not in a clan."));
        } else if (chatMode.remove(player.getUniqueId())) {
            player.sendMessage(MM.deserialize("<gray>Clan chat <red>off</red>: you talk to everyone again."));
        } else {
            chatMode.add(player.getUniqueId());
            player.sendMessage(MM.deserialize("<gray>Clan chat <green>on</green>: only your clan sees what you type. /clan chat to switch back."));
        }
    }

    private void top(Player player) {
        player.sendMessage(MM.deserialize("<gold><b>⚔ Top clans</b> <gray>(sum of the members' Heart power)"));
        List<Clan> ranking = ranking();
        if (ranking.isEmpty()) {
            player.sendMessage(MM.deserialize("<gray>No clans yet: /clan to found one."));
        }
        for (int i = 0; i < Math.min(10, ranking.size()); i++) {
            Clan clan = ranking.get(i);
            player.sendMessage(MM.deserialize("<yellow>#" + (i + 1) + " <white>[" + clan.tag + "] " + clan.name + " <gray>· " + clan.members.size()
                    + " members · <aqua>" + String.format("%,d", power(clan)) + " power"));
        }
    }

    /** Spawn board text. */
    public String board() {
        StringBuilder text = new StringBuilder("<dark_aqua><b>⚔ TOP CLANS</b>");
        List<Clan> ranking = ranking();
        if (ranking.isEmpty()) {
            return text.append("\n<gray>No clans yet.\n<gray>Found one with /clan!").toString();
        }
        for (int i = 0; i < Math.min(5, ranking.size()); i++) {
            Clan clan = ranking.get(i);
            text.append("\n<yellow>#").append(i + 1).append(" <white>[").append(clan.tag).append("] ").append(clan.name)
                    .append(" <gray>· <aqua>").append(String.format("%,d", power(clan))).append(" power");
        }
        return text.toString();
    }

    // ---------------------------------------------------------------- menu

    public void open(Player player) {
        Clan clan = memberOf.get(player.getUniqueId());
        Menu menu = new Menu(36, MM.deserialize("<dark_gray>" + (clan == null ? "Clans" : "[" + clan.tag + "] " + clan.name)));
        Economy economy = plugin.economy();
        double cost = plugin.getConfig().getDouble("clans.create-cost", 10000);
        if (clan == null) {
            menu.set(11, Menu.item(Material.WHITE_BANNER, "<gold><b>Found a clan", "Pick a [TAG] and a name.", "Costs " + (economy == null ? cost : economy.format(cost)),
                    "", "Clanmates can't hurt each other, share", "claims, and their Hearts boost each other.", "<yellow>Click to start"),
                    p -> TextPrompt.ask(plugin, p, "Clan tag", "2-5 letters or numbers, shown in chat like [WAR].", "Tag", "",
                            tag -> TextPrompt.ask(plugin, p, "Clan name", "3-20 letters, numbers or spaces.", "Name", "", name -> create(p, tag, name))));
            List<Clan> open = invitesFor(player.getUniqueId());
            if (open.isEmpty()) {
                menu.set(13, Menu.item(Material.PAPER, "<gray>No invites", "Ask a clan leader to invite you"), p -> {});
            }
            for (int i = 0; i < Math.min(5, open.size()); i++) {
                Clan invited = open.get(i);
                menu.set(13 + i, Menu.item(Material.LIME_BANNER, "<green><b>Join [" + invited.tag + "] " + invited.name,
                        invited.members.size() + "/" + maxMembers() + " members", "<yellow>Click to accept the invite"), p -> {
                    p.closeInventory();
                    accept(p, invited.tag);
                });
            }
        } else {
            boolean leader = clan.leader.equals(player.getUniqueId());
            menu.set(4, Menu.item(Material.BLUE_BANNER, "<dark_aqua><b>[" + clan.tag + "] " + clan.name,
                    "Leader: <white>" + Bukkit.getOfflinePlayer(clan.leader).getName(), clan.members.size() + "/" + maxMembers() + " members",
                    "Clan power: <aqua>" + String.format("%,d", power(clan)), "", "Allies: no friendly fire, shared claims,", "Hearts boost each other, no bounties."), p -> {});
            int slot = 9;
            for (UUID id : clan.members) {
                OfflinePlayer member = Bukkit.getOfflinePlayer(id);
                boolean canKick = leader && !id.equals(player.getUniqueId());
                menu.set(slot++, head(member, (member.isOnline() ? "<green>● " : "<gray>○ ") + member.getName() + (id.equals(clan.leader) ? " <gold>👑 leader" : ""),
                        canKick ? "<red>Shift + right-click: kick" : ""), (p, click) -> {
                    if (canKick && click == ClickType.SHIFT_RIGHT) {
                        kick(p, member);
                        open(p);
                    }
                });
            }
            menu.set(28, Menu.item(Material.EMERALD, "<green><b>Invite a player", "Pick someone online"), this::pickInvite);
            menu.set(29, Menu.item(Material.WRITABLE_BOOK, "<aqua><b>Clan chat: " + (chatMode.contains(player.getUniqueId()) ? "<green>ON" : "<red>OFF"),
                    "ON: what you type goes to the clan only", "Or one message: /clan chat <message>"), p -> {
                toggleChat(p);
                open(p);
            });
            menu.set(33, Menu.item(leader ? Material.TNT : Material.OAK_DOOR, leader ? "<red><b>Disband the clan" : "<red><b>Leave the clan",
                    leader ? "Everyone is removed" : "You lose access to their claims"),
                    p -> MainMenu.confirm(plugin, p, leader ? "Disband [" + clan.tag + "]?" : "Leave [" + clan.tag + "]?",
                            q -> {
                                if (leader) {
                                    disband(q);
                                } else {
                                    remove(clan, q.getUniqueId(), "left");
                                }
                            }, this::open));
        }
        menu.set(31, Menu.item(Material.GOLDEN_HELMET, "<gold><b>Top clans", "Ranked by their Hearts' power"), p -> {
            p.closeInventory();
            top(p);
        });
        menu.back(p -> MainMenu.open(plugin, p));
        player.openInventory(menu.getInventory());
    }

    private void pickInvite(Player player) {
        List<? extends Player> free = Bukkit.getOnlinePlayers().stream().filter(p -> !memberOf.containsKey(p.getUniqueId())).limit(27).toList();
        Menu menu = new Menu(36, MM.deserialize("<dark_gray>Invite to your clan"));
        for (int i = 0; i < free.size(); i++) {
            Player target = free.get(i);
            menu.set(i, head(target, "<white>" + target.getName(), "Click to invite"), p -> {
                p.closeInventory();
                invite(p, target);
            });
        }
        if (free.isEmpty()) {
            menu.set(13, Menu.item(Material.PAPER, "<gray>Nobody online without a clan", "Or type /clan invite <name>"), p -> {});
        }
        menu.back(this::open);
        player.openInventory(menu.getInventory());
    }

    private static ItemStack head(OfflinePlayer owner, String name, String... lore) {
        ItemStack head = Menu.item(Material.PLAYER_HEAD, name, lore);
        head.editMeta(SkullMeta.class, meta -> meta.setOwningPlayer(owner));
        return head;
    }

    private void save() {
        YamlConfiguration data = new YamlConfiguration();
        clans.forEach((key, clan) -> {
            data.set(key + ".tag", clan.tag);
            data.set(key + ".name", clan.name);
            data.set(key + ".leader", clan.leader.toString());
            data.set(key + ".founder", clan.founder.toString());
            data.set(key + ".paid", clan.paid);
            data.set(key + ".members", new ArrayList<>(clan.members.stream().map(UUID::toString).toList()));
        });
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save clans.yml: " + exception.getMessage());
        }
    }
}
