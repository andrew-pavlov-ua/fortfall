package io.github.andrew_pavlov_ua.fortfall.heart;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.heart.HeartStore.Heart;
import io.github.andrew_pavlov_ua.fortfall.menus.Menu;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.Consumer;

import static io.github.andrew_pavlov_ua.fortfall.heart.FortressHearts.roman;
import static io.github.andrew_pavlov_ua.fortfall.menus.Menu.item;

/**
 * /guide → Fortress Heart: what the Heart is (middle) and its five levels below (stack size = level), with each level's
 * bonuses and cost. If the viewer owns a Heart, the levels they reached are marked.
 */
public final class HeartGuide {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private HeartGuide() {}

    public static void open(FortfallPlugin plugin, Player player, Consumer<Player> back) {
        FortressHearts hearts = plugin.hearts();
        HeartRules rules = hearts.rules();
        Heart mine = hearts.store().of(player.getUniqueId());
        Menu menu = new Menu(45, MM.deserialize("<dark_gray>Fortress Heart guide"));
        menu.set(13, item(Material.LODESTONE, "<gold><b>Fortress Heart",
                "Your base's soul. One per claim, placed",
                "in your own claim. Craft it from diamonds,",
                "gold, obsidian and a lodestone (/recipes)",
                "or buy one on /ah: it keeps its level.",
                "",
                "<gold>Treasury:</gold> " + Math.round(rules.autoDepositPercent()) + "% of what you earn flows in,",
                "+" + rules.dailyInterestPercent() + "% interest a day. With several Hearts,",
                "your main one (highest level) gets the income,",
                "interest and claim blocks.",
                "<light_purple>Bonuses:</light_purple> claim blocks, faster spawners, Regen",
                "(+ Haste) in your claim, respawn at it, no mobs",
                "(switchable), alerts when strangers walk in,",
                "Reinforced Obsidian tiers up to its level,",
                "Claim Alarm range, and storage for the Star",
                "Shards your Star Shard Spawners find.",
                "<light_purple>Squad:</light_purple> friends' Hearts within " + rules.resonanceRange() + " blocks add",
                "+1 bonus level each (max +" + rules.maxResonance() + ").",
                "<red>Raids:</red> others right-click it and survive " + rules.crackSeconds(1, true) + "s+",
                "to crack it: they steal part of the Treasury",
                "and it loses a level (" + rules.offlineCrackMultiplier() + "x slower if you're offline).",
                "",
                mine == null ? "<yellow>Levels are below ↓" : "<green>Yours: level " + roman(mine.level) + ", right-click it to manage"), p -> {});
        for (int level = 1; level <= rules.maxLevel(); level++) {
            List<String> lore = HeartMenu.levelLore(hearts, rules, level);
            boolean reached = mine != null && level <= mine.level;
            if (mine != null) {
                lore.add("");
                lore.add(reached ? (level == mine.level ? "<green>★ Your Heart's level" : "<green>✔ You reached this") : "<gray>Not reached yet");
            }
            ItemStack icon = item(Material.LODESTONE, (reached ? "<gold><b>" : "<yellow><b>") + "Level " + roman(level), lore.toArray(String[]::new));
            icon.setAmount(level);
            int lvl = level;
            icon.editMeta(meta -> meta.setEnchantmentGlintOverride(mine != null && lvl == mine.level));
            menu.set(28 + level, icon, p -> {}); // slots 29-33: centred under the Heart (slot 13)
        }
        menu.back(back);
        player.openInventory(menu.getInventory());
    }
}
