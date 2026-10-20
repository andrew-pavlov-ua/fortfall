package io.github.andrew_pavlov_ua.fortfall.heart;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.heart.HeartStore.Heart;
import io.github.andrew_pavlov_ua.fortfall.menus.Menu;
import io.github.andrew_pavlov_ua.fortfall.menus.TextPrompt;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static io.github.andrew_pavlov_ua.fortfall.heart.FortressHearts.roman;
import static io.github.andrew_pavlov_ua.fortfall.menus.Menu.item;

/**
 * Right-click a Heart (or /menu → My Fortress Heart). Top row: the key numbers. Middle: the level path I-V as hearts
 * (full = reached, broken = locked) with each level's bonuses and cost; click the next one to upgrade. Bottom: actions.
 * Friends see it read-only.
 */
public final class HeartMenu {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private HeartMenu() {}

    public static void open(FortfallPlugin plugin, FortressHearts hearts, Player player, Heart heart) {
        HeartRules rules = hearts.rules();
        boolean owner = heart.owner.equals(player.getUniqueId());
        int effective = hearts.effectiveLevel(heart);
        int resonance = effective - heart.level;
        long shield = heart.shieldUntil - System.currentTimeMillis();
        boolean main = hearts.isMain(heart);
        Menu menu = new Menu(54, MM.deserialize("<dark_gray>" + hearts.ownerName(heart) + "'s Fortress Heart"));

        // Top row: what matters most.
        menu.set(1, item(Material.GOLD_BLOCK, "<gold><b>Treasury: " + hearts.format(heart.treasury),
                main ? Math.round(rules.autoDepositPercent()) + "% of everything " + (owner ? "you earn" : "the owner earns") + " flows in"
                        : "Earnings flow into the main Heart, not this one",
                main ? "Interest: <green>+" + hearts.format(Math.min(heart.treasury * rules.dailyInterestPercent() / 100, rules.dailyInterestCap()))
                        + "</green> a day now" : "No interest: only the main Heart earns it",
                "(" + rules.dailyInterestPercent() + "% of the Treasury, max " + hearts.format(rules.dailyInterestCap()) + " a day)",
                "Main Heart = the highest level one (then richest).",
                "<red>Raiders who crack the Heart steal part of it"), p -> {});
        menu.set(3, item(Material.LODESTONE, "<gold><b>Level " + roman(heart.level) + " <gray>(bonus level " + effective + ")",
                "Owner: <white>" + hearts.ownerName(heart),
                "Bonus level = Heart level + Squad bonus",
                "Bonuses use the bonus level"), p -> {});
        menu.set(5, item(Material.SHIELD, "<aqua><b>Defense",
                "Cracking takes <white>" + rules.crackSeconds(heart.level, true) + "s</white>, <white>"
                        + rules.crackSeconds(heart.level, false) + "s</white> while " + (owner ? "you're" : "the owner is") + " offline",
                "A crack steals <white>" + Math.round(rules.stealFraction(heart.level) * 100) + "%</white> and costs 1 level",
                shield > 0 ? "<green>🛡 Shielded for " + FortressHearts.duration(shield) : "<gray>No shield (" + rules.shieldHours() + "h after each crack)"), p -> {});
        menu.set(7, item(Material.AMETHYST_CLUSTER, "<light_purple><b>Squad bonus: +" + resonance,
                "Friends' Hearts within " + rules.resonanceRange() + " blocks of this one",
                "add +1 bonus level each (max +" + rules.maxResonance() + ")",
                "Build your team's Hearts close together!"), p -> {});

        // Middle: the level path.
        menu.set(13, item(Material.KNOWLEDGE_BOOK, "<gold><b>How leveling works",
                "Upgrade with money + materials (+ Star Shards).",
                "Each level gives more claim blocks, faster",
                "spawners, a longer crack time and a smaller",
                "share stolen. From bonus level 3: Haste.",
                "<dark_purple>Your level is the highest Reinforced",
                "<dark_purple>Obsidian tier that counts in your claim.",
                "<red>A successful crack drops your Heart 1 level."), p -> {});
        for (int level = 1; level <= rules.maxLevel(); level++) {
            menu.set(19 + level, levelIcon(hearts, rules, heart, level, owner), levelClick(plugin, hearts, heart, level, owner));
        }

        // Always-on bonuses.
        menu.set(31, item(Material.ENCHANTED_BOOK, "<light_purple><b>Active bonuses (bonus level " + effective + ")",
                main ? "• +" + rules.claimBlocksPerLevel() * effective + " claim blocks" : "• Claim blocks: from the main Heart only",
                "• Spawners in the claim " + Math.round(rules.spawnerSpeedPerLevel() * effective) + "% faster",
                "• Regeneration I" + (effective >= 3 ? " + Haste I" : "") + " for owner and friends in the claim",
                main ? "• Respawn at this Heart (unless you have a bed)" : "• Respawn: at your main Heart, not this one",
                heart.noHostileMobs ? "• No hostile mobs spawn in the claim" : "• Hostile mobs allowed (switched off)",
                "• Alerts when strangers walk in",
                "• Reinforced Obsidian up to tier " + roman(heart.level) + " at full strength"), p -> {});

        menu.back(p -> io.github.andrew_pavlov_ua.fortfall.menus.MainMenu.open(plugin, p));
        if (owner) {
            menu.set(46, item(Material.GOLD_INGOT, "<green><b>Deposit", "Put money into the Treasury"),
                    p -> TextPrompt.ask(plugin, p, "Deposit", "Money to put into your Heart's Treasury.", "Amount", "1000",
                            text -> p.sendMessage(MM.deserialize(hearts.deposit(p, heart, parse(text))))));
            menu.set(47, item(Material.GOLD_NUGGET, "<yellow><b>Withdraw", "Take money out of the Treasury", "<red>Not in combat or while being cracked", "<red>Not from afar while raiders are inside"),
                    p -> TextPrompt.ask(plugin, p, "Withdraw", "Treasury: " + hearts.format(heart.treasury), "Amount",
                            String.valueOf((long) heart.treasury), text -> p.sendMessage(MM.deserialize(hearts.withdraw(p, heart, parse(text))))));
            menu.set(49, item(heart.noHostileMobs ? Material.ZOMBIE_HEAD : Material.SKELETON_SKULL,
                    heart.noHostileMobs ? "<green><b>Hostile mobs: OFF" : "<red><b>Hostile mobs: ON",
                    heart.noHostileMobs ? "No hostile mobs spawn in your claim" : "Hostile mobs spawn in your claim as normal",
                    "<yellow>Click to switch"), p -> {
                hearts.toggleHostileMobs(heart);
                open(plugin, hearts, p, heart);
            });
            menu.set(50, item(Material.NETHER_STAR, "<light_purple><b>Star Shards: " + heart.starShards,
                    "Found by your Star Shard Spawners", heart.starShards > 0 ? "<yellow>Click to take them" : "<gray>None yet"),
                    p -> {
                        p.sendMessage(MM.deserialize(hearts.takeShards(p, heart)));
                        open(plugin, hearts, p, heart);
                    });
            menu.set(52, item(Material.BARRIER, "<red><b>Pick up the Heart", "Pays the Treasury and Star Shards out to you", "and gives the Heart back as an item",
                    "(it keeps its level, so you can sell it on /ah)",
                    "<red>Without a Heart, Reinforced Obsidian above",
                    "<red>tier I loses a tier every " + hearts.upkeepHours() + "h"),
                    p -> confirmPickUp(plugin, hearts, p, heart));
        } else if (player.getGameMode() == org.bukkit.GameMode.SPECTATOR) { // staff looking around: show what's stored, change nothing
            menu.set(50, item(Material.NETHER_STAR, "<light_purple><b>Star Shards: " + heart.starShards, "Found by the owner's Star Shard Spawners"), p -> {});
        }
        player.openInventory(menu.getInventory());
    }

    /** Full heart = reached, broken heart = not yet; glowing = current level. */
    private static ItemStack levelIcon(FortressHearts hearts, HeartRules rules, Heart heart, int level, boolean owner) {
        boolean reached = level <= heart.level;
        boolean next = level == heart.level + 1;
        List<String> lore = levelLore(hearts, rules, level);
        lore.add("");
        lore.add(reached ? (level == heart.level ? "<green>★ Current level" : "<green>✔ Reached")
                : next ? (owner ? "<yellow>▶ Click to upgrade" : "<yellow>Next level") : "<red>🔒 Locked");
        ItemStack icon = item(reached ? Material.HEART_POTTERY_SHERD : Material.HEARTBREAK_POTTERY_SHERD,
                (reached ? "<red><b>❤ " : "<gray><b>💔 ") + "Level " + roman(level), lore.toArray(String[]::new));
        icon.editMeta(meta -> meta.setEnchantmentGlintOverride(level == heart.level));
        return icon;
    }

    /** What a level gives and what it costs to reach (shared with the Heart guide). */
    static List<String> levelLore(FortressHearts hearts, HeartRules rules, int level) {
        List<String> lore = new ArrayList<>();
        lore.add("<gray>At this level:");
        lore.add("• +" + rules.claimBlocksPerLevel() * level + " claim blocks");
        lore.add("• Spawners " + Math.round(rules.spawnerSpeedPerLevel() * level) + "% faster");
        lore.add("• Crack time " + rules.crackSeconds(level, true) + "s (" + rules.crackSeconds(level, false) + "s offline)");
        lore.add("• Cracks steal " + Math.round(rules.stealFraction(level) * 100) + "%");
        lore.add("• Reinforced Obsidian up to tier " + roman(level));
        if (level >= 3) {
            lore.add("• Haste I in your claim");
        }
        HeartRules.Upgrade cost = rules.upgradeTo(level);
        if (cost != null) {
            lore.add("");
            lore.add("<gray>Cost to reach:");
            lore.add("• <gold>" + hearts.format(cost.money()));
            cost.materials().forEach((m, n) -> lore.add("• " + n + "x " + m.name().toLowerCase(Locale.ROOT).replace('_', ' ')));
            if (cost.starShards() > 0) {
                lore.add("• <light_purple>" + cost.starShards() + " Star Shards");
            }
        } else {
            lore.add("");
            lore.add("<gray>Every Heart starts here.");
        }
        return lore;
    }

    private static java.util.function.Consumer<Player> levelClick(FortfallPlugin plugin, FortressHearts hearts, Heart heart, int level, boolean owner) {
        return p -> {
            if (owner && level == heart.level + 1) {
                p.sendMessage(MM.deserialize(hearts.upgrade(p, heart)));
                open(plugin, hearts, p, heart);
            }
        };
    }

    private static void confirmPickUp(FortfallPlugin plugin, FortressHearts hearts, Player player, Heart heart) {
        Menu menu = new Menu(27, MM.deserialize("<dark_gray>Pick up your Heart?"));
        menu.set(11, item(Material.LIME_CONCRETE, "<green><b>Yes, pick it up"), p -> {
            p.closeInventory();
            hearts.pickUp(p, heart);
        });
        menu.set(15, item(Material.RED_CONCRETE, "<red><b>No"), p -> open(plugin, hearts, p, heart));
        player.openInventory(menu.getInventory());
    }

    private static double parse(String text) {
        try {
            double value = Double.parseDouble(text.replace(",", "").replace("$", ""));
            return Double.isFinite(value) ? Math.floor(value * 100) / 100 : -1;
        } catch (NumberFormatException exception) {
            return -1;
        }
    }
}
