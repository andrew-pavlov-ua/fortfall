package io.github.andrew_pavlov_ua.fortfall.menus;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * /guide (and /menu → Guide): every mechanic in plain words. Hover a topic to read it; click to get it in chat
 * (easier on Bedrock and for long reads).
 */
public final class GuideMenu {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private record Topic(Material icon, String title, List<String> lines) {}

    private static final List<Topic> TOPICS = List.of(
            new Topic(Material.COMPASS, "<green><b>Getting started", List.of(
                    "1. /menu opens everything.",
                    "2. Go wild: /rtp. Find a spot for your base.",
                    "3. Claim it: golden shovel, right-click two",
                    "   opposite corners, one low and one high:",
                    "   that's the height range nobody else can",
                    "   build in or open chests. Change it with",
                    "   /claim height and /claim deep.",
                    "4. /sethome so you can come back (/home).",
                    "5. Earn money, get a Fortress Heart, raid!")),
            new Topic(Material.TNT, "<red><b>Raids", List.of(
                    "Claims stop building and chest stealing,",
                    "but NOT TNT: TNT placed in someone's claim",
                    "primes itself. Creepers can't hurt claims.",
                    "Breach Charges blast obsidian. Reinforced",
                    "Obsidian (tiers I-V) takes 3 to 14 charges,",
                    "but only up to its Heart's level. Charges are",
                    "the only way through; the Mason's Pickaxe is",
                    "for building. Hit walls can't be picked up",
                    "for 10 min, so no repairs mid-raid.",
                    "Claim Alarms warn you when bombs go off.",
                    "Spawners can be silk-touched out of claims.",
                    "After a PvP hit you can't /home, /rtp, /tpa",
                    "or use /ec for 15s, and logging out kills you.")),
            new Topic(Material.LODESTONE, "<gold><b>Fortress Heart", List.of(
                    "Your base's soul: a Treasury, bonuses for",
                    "you and your friends, 5 levels to unlock,",
                    "and a target for raiders. One per claim.",
                    "Its level is the strongest Reinforced",
                    "Obsidian tier that counts in that claim;",
                    "without a Heart, walls above tier I wear",
                    "down a tier a day. /heart opens its panel",
                    "from anywhere, even when it's walled in.",
                    "Craft it: diamonds, gold, obsidian, lodestone.")),
            new Topic(Material.GOLDEN_HELMET, "<gold><b>The Crown", List.of(
                    "The strongest Fortress Heart wears the",
                    "Crown: a 👑 next to its owner's name.",
                    "Power = Heart level x1,000 + Treasury/$100.",
                    "Every 30 min the server tells everyone",
                    "roughly where the Crown's Heart is.",
                    "The Crown pays into its Treasury hourly,",
                    "so the prize grows. Crack it to take it!",
                    "Top 5: board at spawn, or /menu.")),
            new Topic(Material.NETHER_STAR, "<light_purple><b>Starfall", List.of(
                    "Every ~2 hours a Star crashes in the wild.",
                    "You get 5 minutes' warning and coordinates.",
                    "Look for the purple beam. Beat the guards,",
                    "right-click the beacon and hold it for 45s",
                    "without getting hit: more guards keep coming.",
                    "Winner gets Star Shards and money. Shards",
                    "craft Star Charges, the Stellar Pickaxe,",
                    "Astral Blade and Star Shard Spawners, and level up",
                    "Hearts and walls. /menu shows the next one.")),
            new Topic(Material.SUNFLOWER, "<yellow><b>Money", List.of(
                    "Everyone starts at $0. /journey: 11 first",
                    "steps pay $5,850. /daily: money every day.",
                    "The server buys MANUAL WORK: mined diamonds",
                    "$80, netherite scrap $150, raw gold $5, raw",
                    "iron $3, coal/lapis $2, ores, logs $1, and",
                    "crafted gear: diamond/netherite tools and",
                    "armor pay ~10% more than their materials.",
                    "/sell hand, /sell all or /sellgui: players'",
                    "best buy orders take your items first, the",
                    "server buys the rest (no enchanted gear).",
                    "Almost everything sells: hand work pays",
                    "best, farmable stuff little (stone ~$3/stack).",
                    "AFK income = spawners from /shop: $240-540",
                    "an hour each (pay back in ~30h), sold from",
                    "the spawner menu. Stay within 64 blocks.",
                    "/market: prices dip when lots is sold.",
                    "/shop: FORTFALL items and spawners, plus a",
                    "Starter Market of blocks and food while",
                    "the server is small.")),
            new Topic(Material.SPAWNER, "<gold><b>Spawners", List.of(
                    "No mobs spawn: loot and XP pile up inside.",
                    "Right-click to collect or sell it.",
                    "Sneak-place spawners onto each other to stack.",
                    "Buy them in /shop or silk-touch dungeon ones.",
                    "Only you (and friends) can use yours, but",
                    "raiders can mine them out of your claim!",
                    "Star Shard Spawner: 16 Star Shards around a",
                    "Blaze spawner. While a player is near, it",
                    "sometimes finds a Star Shard, kept in the",
                    "Fortress Heart of the claim it stands in.")),
            new Topic(Material.NETHER_STAR, "<aqua><b>Ranks", List.of(
                    "Every rank from VIP up has a weekly kit: /kits.",
                    "/ranks: VIP up to Emperor, sold in /store",
                    "or won from rank cases (/cases). Ranks give homes,",
                    "claim blocks, AH slots, faster /rtp and",
                    "handy commands. They never make you stronger",
                    "in a fight.")),
            new Topic(Material.PLAYER_HEAD, "<green><b>Friends", List.of(
                    "/friend add <name> (or /menu → Friends).",
                    "Friends can build and open chests in each",
                    "other's claims, can't hurt each other, and",
                    "their Hearts boost yours. Max 10.")),
            new Topic(Material.CRAFTING_TABLE, "<yellow><b>Custom items", List.of(
                    "Raid gear, weapons with powers and armor",
                    "sets. /recipes shows how to craft each one",
                    "and which mobs drop them. Some are in /shop.",
                    "Star items need Star Shards from Starfall.")),
            new Topic(Material.NAME_TAG, "<gold><b>Titles", List.of(
                    "Monthly Seasons: longest Crown reign, most",
                    "Hearts cracked, most Stars claimed win the",
                    "Monarch, Warlord and Star Lord titles.",
                    "Do big things, earn titles: crack a Heart,",
                    "claim a Star, yoink a spawner...",
                    "/menu → Titles to see them all and pick the",
                    "one shown next to your name.")),
            new Topic(Material.BARRIER, "<red><b>Rules", List.of(
                    "No hacked clients. X-ray doesn't work here:",
                    "hidden blocks aren't sent, and suspicious",
                    "mining alerts staff.",
                    "Register a password and keep it secret:",
                    "anyone can try to log in with your name.",
                    "Be fair. Raiding is the game, griefing",
                    "spawn or scamming is not.")),
            new Topic(Material.BOOK, "<white><b>Commands", List.of(
                    "/pwarp: player warps · /stats: player stats",
                    "Type [item] in chat to show what you hold.",
                    "/menu  /guide  /heart  /shop  /ah  /order",
                    "/ranks  /clan  /cases  /daily  /vote",
                    "/recipes  /sell hand  /bal  /pay <p> <$>",
                    "/sethome <name>  /home <name>  /spawn  /rtp",
                    "/claim help  /friend help  /tpa <player>",
                    "/msg <player>  /titles")));

    private GuideMenu() {}

    public static void open(FortfallPlugin plugin, Player player) {
        List<Topic> topics = TOPICS;
        Menu menu = new Menu(topics.size() + 9, MM.deserialize("<dark_gray>How FORTFALL works"));
        for (int i = 0; i < topics.size(); i++) {
            Topic topic = topics.get(i);
            String[] lore = topic.lines().stream().map(line -> "<white>" + line).toList().toArray(new String[0]);
            String[] withHint = java.util.Arrays.copyOf(lore, lore.length + 2);
            withHint[lore.length] = "";
            boolean heart = topic.icon() == Material.LODESTONE; // opens its own guide window
            withHint[lore.length + 1] = heart ? "<yellow>▶ Click to open the Heart guide" : "<yellow>Click to read it in chat";
            if (heart) {
                menu.set(i, Menu.item(topic.icon(), topic.title(), withHint),
                        p -> io.github.andrew_pavlov_ua.fortfall.heart.HeartGuide.open(plugin, p, back -> open(plugin, back)));
                continue;
            }
            menu.set(i, Menu.item(topic.icon(), topic.title(), withHint), p -> {
                p.closeInventory();
                p.sendMessage(MM.deserialize("<dark_gray>───── </dark_gray>" + topic.title() + "<dark_gray> ─────"));
                topic.lines().forEach(line -> p.sendMessage(MM.deserialize("<gray>" + line)));
            });
        }
        menu.back(p -> MainMenu.open(plugin, p));
        player.openInventory(menu.getInventory());
    }
}
