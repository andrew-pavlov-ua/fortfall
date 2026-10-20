package io.github.andrew_pavlov_ua.fortfall.menus;

import com.earth2me.essentials.Essentials;
import com.earth2me.essentials.User;
import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import me.ryanhamshire.GriefPrevention.PlayerData;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

import static io.github.andrew_pavlov_ua.fortfall.menus.Menu.item;

/**
 * /menu: one place to reach everything, plus point-and-click homes, claims and friends. Every button runs the normal
 * command as if typed (player.chat), so permissions, combat blocking and the /home + /claim rewrites all still apply.
 */
public final class MainMenu {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private MainMenu() {}

    public static void open(FortfallPlugin plugin, Player player) {
        plugin.journey().done(player, "menu");
        // Layout: top bar (you), then 4-wide blocks with a gap: Travel | Market, Base | Trade, and Glory along the bottom.
        Menu menu = new Menu(54, MM.deserialize("<dark_gray>FORTFALL Menu"));
        var clan = plugin.clans().of(player.getUniqueId());
        menu.set(3, item(Material.GOLD_BLOCK, "<gold><b>🛒 Store", "Ranks, rank cases, case keys", plugin.supporters().goalLine(), "<gray>At 100%: a Cosmetic Key for everyone online", "<yellow>Click to browse"),
                p -> run(p, "store"));
        menu.set(5, item(Material.JUKEBOX, "<aqua><b>🗳 Vote", "Vote on server lists every day:", "$250 a vote, streak keys,",
                "vote parties, monthly top voters"), p -> plugin.votes().open(p));
        menu.set(6, item(Material.VAULT, "<gold><b>🗝 Cases", "Open cases with keys: kill effects,", "money, raid gear, ranks.",
                "Keys: Heart upgrades, Starfall, Journey,", "top-rank kits, or buy them on /ah"), p -> plugin.cases().openMenu(p));
        menu.set(30, item(Material.BLUE_BANNER, "<dark_aqua><b>⚔ Clans", clan == null ? "Found or join a clan:" : "Your clan: <white>[" + clan.tag() + "] " + clan.name(),
                "no friendly fire, shared claims,", "Hearts boost each other, clan chat,", "TOP CLANS board at spawn"), p -> plugin.clans().open(p));
        menu.set(4, item(Material.KNOWLEDGE_BOOK, "<white><b>📖 How FORTFALL works", "New? Start here: raids, the Heart,", "Starfall, money, ranks, rules..."),
                p -> GuideMenu.open(plugin, p));
        var wornTitle = plugin.titles().worn(player.getUniqueId());
        menu.set(50, item(Material.NAME_TAG, "<gold><b>Titles", wornTitle == null ? "Earn them by doing big things" : "Wearing: " + wornTitle.display,
                "Pick the one next to your name"), p -> plugin.titles().openMenu(p));
        menu.set(23, item(Material.EMERALD, "<green><b>Shop", "Raid items, weapons, armor, spawners"), p -> run(p, "shop"));
        menu.set(26, item(Material.GOLD_INGOT, "<gold><b>Auction House", "Buy and sell with players", "Sell: hold an item, /ah sell <price>"), p -> run(p, "ah"));
        menu.set(32, item(Material.BARREL, "<aqua><b>Buy Orders", "Ask players for items, or fill their orders"), p -> run(p, "order"));
        menu.set(33, item(Material.DIAMOND, "<light_purple><b>Ranks", "Every rank and its perks", "Sold in the store, or won from rank cases"), p -> run(p, "ranks"));
        menu.set(35, item(Material.CRAFTING_TABLE, "<yellow><b>Recipes", "How to craft every custom item"), p -> run(p, "recipes"));
        menu.set(24, item(Material.HOPPER, "<green><b>Sell items", "Put items in, see the price, click SELL:", "everything with a price is sold",
                "Buys mined and crafted goods: diamonds,", "netherite, coal, lapis, crafted gear.", "Rest: /ah or /order"), p -> run(p, "sellgui"));
        menu.set(18, item(Material.BEACON, "<white><b>Spawn", "Teleport to spawn"), p -> run(p, "spawn"));
        menu.set(20, item(Material.RED_BED, "<red><b>Homes", "Teleport, set and delete homes"), p -> homes(plugin, p));
        menu.set(27, item(Material.GOLDEN_SHOVEL, "<gold><b>Claims", "Protect your land, trust players"), p -> claims(plugin, p));
        menu.set(29, item(Material.LEAD, "<green><b>Friends", "Shared claims, no friendly fire"), p -> friends(plugin, p));
        menu.set(19, item(Material.ENDER_PEARL, "<dark_aqua><b>Random teleport", "Somewhere new in the wild"), p -> run(p, "rtp"));
        menu.set(47, item(Material.NETHER_STAR, "<light_purple><b>Starfall", plugin.starfall().status(),
                "Win Stars for Star Shards: the only way", "to craft top-tier Star items (/recipes)"), p -> {
            p.closeInventory();
            p.sendMessage(MM.deserialize("<light_purple>☄ " + plugin.starfall().status()));
        });
        boolean dailyReady = plugin.daily().readyIn(player.getUniqueId()) == 0;
        ItemStack dailyIcon = item(Material.CHEST_MINECART, "<gold><b>🎁 Daily reward", plugin.daily().status(player.getUniqueId()),
                "More money for every day in a row (7 max)");
        dailyIcon.editMeta(meta -> meta.setEnchantmentGlintOverride(dailyReady));
        menu.set(8, dailyIcon, p -> run(p, "daily"));
        menu.set(49, item(Material.TOTEM_OF_UNDYING, "<gold><b>🏆 Season",
                plugin.seasons().summary().toArray(String[]::new)), p -> {});
        menu.set(21, item(Material.OAK_HANGING_SIGN, "<aqua><b>Player warps", "Visit other players' shops and bases,", "or publish your own"),
                p -> plugin.playerWarps().open(p));
        ItemStack statsHead = item(Material.PLAYER_HEAD, "<white><b>My stats", "Kills, playtime, Hearts, Stars...", "Look up any player too");
        statsHead.editMeta(org.bukkit.inventory.meta.SkullMeta.class, meta -> meta.setOwningPlayer(player));
        menu.set(0, statsHead, p -> StatsMenu.open(plugin, p, p));
        var next = plugin.journey().next(player.getUniqueId());
        menu.set(7, item(Material.WRITABLE_BOOK, "<gold><b>🧭 Starter Journey", next == null ? "<green>✔ All done!" : "Next: <yellow>" + next.title(),
                next == null ? "" : "<green>+$" + String.format("%,d", next.reward()), "First steps that pay: $"
                + String.format("%,d", io.github.andrew_pavlov_ua.fortfall.journey.Journey.total()) + " in total"), p -> plugin.journey().open(p));
        menu.set(25, item(Material.SPYGLASS, "<green><b>📈 Market prices", "What the server buys, at today's price.", "Prices dip when lots is sold,",
                "then recover over a few hours."), SellMenu::openPrices);
        menu.set(51, item(Material.FIREWORK_ROCKET, "<light_purple><b>✨ Kill effects", "Your collection: equip one,", "or turn it into an item to trade.", "Buy new ones in /shop (VIP and up)"),
                p -> plugin.killEffects().open(p));
        menu.set(34, item(Material.CHEST, "<gold><b>Kits", "Starter kit + weekly rank kits", "VIP and up: armor, tools, TNT..."),
                p -> KitsMenu.open(plugin, p));
        menu.set(48, item(Material.WITHER_SKELETON_SKULL, "<dark_red><b>☠ Bounties", "Put money on a player's head:", "whoever kills them collects it"),
                p -> plugin.bounties().open(p));
        List<String> crownLore = new java.util.ArrayList<>(plugin.crown().summary());
        String lastHint = plugin.crown().lastHint();
        crownLore.addAll(List.of("", "The strongest Heart wears the Crown.", "Its owner is hunted: crack it to take it!",
                "Every " + plugin.getConfig().getLong("crown.hint-minutes", 30) + " min the server announces its area.",
                lastHint == null ? "<dark_gray>No area announced yet" : "<yellow>" + lastHint));
        menu.set(46, item(Material.GOLDEN_HELMET, "<gold><b>👑 The Crown", crownLore.toArray(String[]::new)), p -> {
            p.closeInventory();
            p.sendMessage(MM.deserialize("<gold><b>👑 The Crown</b></gold> <gray>(power = Heart level x1,000 + Treasury / $100)"));
            plugin.crown().summary().forEach(line -> p.sendMessage(MM.deserialize("  " + line)));
            String hint = plugin.crown().lastHint();
            p.sendMessage(MM.deserialize(hint == null ? "<gray>No area announced yet." : "<yellow>" + hint + "."));
        });
        var heart = plugin.hearts().store().of(player.getUniqueId());
        if (heart != null) {
            menu.set(28, item(Material.LODESTONE, "<gold><b>My Fortress Heart", "Level " + io.github.andrew_pavlov_ua.fortfall.heart.FortressHearts.roman(heart.level)
                    + ", Treasury " + plugin.hearts().format(heart.treasury), "Upgrade, deposit, withdraw",
                    "", "<gray>Your strongest Heart. /heart opens the", "<gray>Heart of the claim you stand in."),
                    p -> io.github.andrew_pavlov_ua.fortfall.heart.HeartMenu.open(plugin, plugin.hearts(), p, heart));
        } else {
            menu.set(28, item(Material.LODESTONE, "<gold><b>Fortress Heart", "Your base's soul: a Treasury, bonuses,",
                    "and a target for raiders. One per claim.", "", "Craft it: diamonds, gold blocks and obsidian", "around a lodestone (/recipes), or buy one", "on /ah. Then place it in your claim."), p -> run(p, "recipes"));
        }
        double balance = plugin.economy() == null ? 0 : plugin.economy().getBalance(player);
        String money = plugin.economy() == null ? "?" : plugin.economy().format(balance);
        menu.set(1, item(Material.SUNFLOWER, "<yellow><b>" + money, "Your balance", "Earn: /sell, /ah, orders, spawners"), p -> {});
        if (player.hasPermission("fortfall.admin")) {
            menu.set(53, item(Material.COMMAND_BLOCK, "<dark_red><b>Admin: test events", "Starfall near you, test items, backups"),
                    p -> AdminMenu.open(plugin, p));
        }
        player.openInventory(menu.getInventory());
    }

    static void homes(FortfallPlugin plugin, Player player) {
        Essentials essentials = (Essentials) Bukkit.getPluginManager().getPlugin("Essentials");
        if (essentials == null) {
            return;
        }
        User user = essentials.getUser(player);
        List<String> homes = user.getHomes();
        int limit = essentials.getSettings().getHomeLimit(user);
        Menu menu = new Menu(homes.size() + 18, MM.deserialize("<dark_gray>Homes (" + homes.size() + "/" + limit + ")"));
        for (int i = 0; i < homes.size() && i < 36; i++) {
            String home = homes.get(i);
            menu.set(i, item(Material.RED_BED, "<white>" + home, "Left-click: teleport", "<red>Shift + right-click: delete"),
                    (p, click) -> {
                        if (click == ClickType.SHIFT_RIGHT) {
                            run(p, "delhome " + home);
                            homes(plugin, p);
                        } else {
                            run(p, "home " + home);
                        }
                    });
        }
        int bottom = menu.getInventory().getSize() - 9;
        menu.back(p -> open(plugin, p));
        menu.set(bottom + 4, item(Material.OAK_SIGN, "<green><b>Set home here", "You choose the name (numbers work)",
                homes.size() >= limit ? "<red>Limit reached: /ranks for more" : homes.size() + "/" + limit + " used"),
                p -> TextPrompt.ask(plugin, p, "Set home", "Name this home. Words or numbers.", "Home name",
                        "home" + (homes.size() + 1), name -> run(p, "sethome " + name)));
        player.openInventory(menu.getInventory());
    }

    // GriefPrevention's own help link is a years-old video; this follows our config (200 + 800 rank bonus at the start, +100/h, at least 5 wide and 100 blocks of area).
    static final List<String> CLAIM_GUIDE = List.of(
            "<dark_gray>───── <gold><b>How to claim land</b></gold> ─────",
            "<yellow>1.</yellow> <gray>Get a <white>golden shovel</white>: craft it from 1 gold ingot + 2 sticks.",
            "<yellow>2.</yellow> <gray>Hold it and <white>right-click one corner</white> of your land.",
            "<yellow>3.</yellow> <gray><white>Right-click the opposite corner</white>. Done: the border lights up.",
            "<yellow>4.</yellow> <gray>At least <white>5 wide</white> and <white>100 blocks</white> of area (10×10). Each block of area costs 1 claim block.",
            "<yellow>5.</yellow> <gray>You start with <white>1,000</white> claim blocks and earn <white>100 per hour</white> played. Ranks add more.",
            "<yellow>6.</yellow> <gray>Resize: right-click a <white>corner</white> with the shovel, then where it should go.",
            "<yellow>7.</yellow> <gray>See borders: right-click with a <white>stick</white>.",
            "<yellow>8.</yellow> <gray>Let friends in: /menu → Claims → <white>Trust a player</white>.",
            "<red>⚠</red> <gray>Claims stop building and chest theft, <red>not TNT</red>. Protect the inside: /guide → Raids.");

    static void claims(FortfallPlugin plugin, Player player) {
        PlayerData data = GriefPrevention.instance.dataStore.getPlayerData(player.getUniqueId());
        Claim here = GriefPrevention.instance.dataStore.getClaimAt(player.getLocation(), false, null);
        boolean ownsHere = here != null && player.getUniqueId().equals(here.getOwnerID());
        Menu menu = new Menu(27, MM.deserialize("<dark_gray>Claims"));
        menu.set(4, item(Material.GOLDEN_SHOVEL, "<gold><b>How to claim",
                "Hold a golden shovel and right-click", "two opposite corners of your land.",
                "A stick shows claim borders.",
                "",
                "<white>" + data.getRemainingClaimBlocks() + "</white> claim blocks left",
                "<white>" + data.getClaims().size() + "</white> claims; more blocks: play, /ranks", "", "<yellow>Click for the step-by-step guide"),
                p -> {
                    p.closeInventory();
                    CLAIM_GUIDE.forEach(line -> p.sendMessage(MM.deserialize(line)));
                });
        menu.set(10, item(Material.GRASS_BLOCK, "<green><b>Claim around me", "Claims a small square where you stand"), p -> run(p, "claim"));
        menu.set(11, item(Material.MAP, "<aqua><b>My claims", "Where they are and your blocks"), p -> run(p, "claim list"));
        menu.set(12, item(Material.PLAYER_HEAD, "<green><b>Trust a player", "They can build and open chests", "in the claim you stand in"),
                p -> TextPrompt.ask(plugin, p, "Trust a player", "Gives build + container access in the claim you are standing in.",
                        "Player name", "", name -> run(p, "claim trust " + name)));
        menu.set(13, item(Material.SKELETON_SKULL, "<yellow><b>Untrust a player", "Removes their access"),
                p -> TextPrompt.ask(plugin, p, "Untrust a player", "Removes their access to the claim you stand in.",
                        "Player name", "", name -> run(p, "claim untrust " + name)));
        menu.set(14, item(Material.BOOK, "<white><b>Who is trusted", "In the claim you stand in"), p -> run(p, "claim trustlist"));
        menu.set(16, item(Material.TNT, "<red><b>Delete this claim", ownsHere ? "Gives the claim blocks back" : "<red>Stand in one of your claims"),
                p -> confirm(plugin, p, "Delete the claim you stand in?", q -> run(q, "claim delete"), q -> claims(plugin, q)));
        menu.back(p -> open(plugin, p));
        menu.set(22, item(Material.WRITABLE_BOOK, "<gray>All claim commands", "/claim help"), p -> run(p, "claim help"));
        player.openInventory(menu.getInventory());
    }

    static void friends(FortfallPlugin plugin, Player player) {
        var friends = plugin.friends();
        List<UUID> mine = friends.friendsOf(player.getUniqueId()).stream().toList();
        List<UUID> requests = friends.requestsFor(player.getUniqueId());
        Menu menu = new Menu(36, MM.deserialize("<dark_gray>Friends (" + mine.size() + "/" + friends.max() + ")"));
        int slot = 0;
        for (UUID id : requests) {
            OfflinePlayer requester = Bukkit.getOfflinePlayer(id);
            menu.set(slot++, head(requester, "<yellow>" + requester.getName() + " wants to be friends",
                    "<green>Left-click: accept", "<red>Right-click: deny"), (p, click) -> {
                run(p, "friend " + (click.isRightClick() ? "deny " : "accept ") + requester.getName());
                friends(plugin, p);
            });
        }
        for (UUID id : mine) {
            OfflinePlayer friend = Bukkit.getOfflinePlayer(id);
            if (slot >= 27) {
                break;
            }
            menu.set(slot++, head(friend, (friend.isOnline() ? "<green>● " : "<gray>○ ") + friend.getName(),
                    friend.isOnline() ? "Online" : "Offline", "<red>Shift + right-click: remove"), (p, click) -> {
                if (click == ClickType.SHIFT_RIGHT) {
                    run(p, "friend remove " + friend.getName());
                    friends(plugin, p);
                }
            });
        }
        menu.back(p -> open(plugin, p));
        menu.set(31, item(Material.EMERALD, "<green><b>Add a friend", "Pick an online player"), p -> addFriend(plugin, p));
        player.openInventory(menu.getInventory());
    }

    private static void addFriend(FortfallPlugin plugin, Player player) {
        var known = plugin.friends().friendsOf(player.getUniqueId());
        List<? extends Player> online = Bukkit.getOnlinePlayers().stream()
                .filter(p -> p != player && !known.contains(p.getUniqueId())).limit(45).toList();
        Menu menu = new Menu(online.size() + 9, MM.deserialize("<dark_gray>Add a friend"));
        for (int i = 0; i < online.size(); i++) {
            Player target = online.get(i);
            menu.set(i, head(target, "<white>" + target.getName(), "Click to send a friend request"), p -> {
                run(p, "friend add " + target.getName());
                p.closeInventory();
            });
        }
        int bottom = menu.getInventory().getSize() - 9;
        menu.back(p -> friends(plugin, p));
        if (online.isEmpty()) {
            menu.set(bottom + 4, item(Material.PAPER, "<gray>Nobody else is online", "Or type /friend add <name>"), p -> {});
        }
        player.openInventory(menu.getInventory());
    }

    public static void confirm(FortfallPlugin plugin, Player player, String question,
                                java.util.function.Consumer<Player> yes, java.util.function.Consumer<Player> no) {
        Menu menu = new Menu(27, MM.deserialize("<dark_gray>" + question));
        menu.set(11, item(Material.LIME_CONCRETE, "<green><b>Yes"), p -> {
            p.closeInventory();
            yes.accept(p);
        });
        menu.set(15, item(Material.RED_CONCRETE, "<red><b>No"), no);
        player.openInventory(menu.getInventory());
    }

    private static ItemStack head(OfflinePlayer owner, String name, String... lore) {
        ItemStack head = item(Material.PLAYER_HEAD, name, lore);
        head.editMeta(org.bukkit.inventory.meta.SkullMeta.class, meta -> meta.setOwningPlayer(owner));
        return head;
    }

    /** As if the player typed it, so command rewrites, permissions and combat blocking apply. */
    private static void run(Player player, String command) {
        player.closeInventory();
        player.chat("/" + command);
    }
}
