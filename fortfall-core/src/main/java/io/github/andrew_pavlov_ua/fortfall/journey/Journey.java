package io.github.andrew_pavlov_ua.fortfall.journey;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.items.CustomItem;
import io.github.andrew_pavlov_ua.fortfall.menus.MainMenu;
import io.github.andrew_pavlov_ua.fortfall.menus.Menu;
import io.github.andrew_pavlov_ua.fortfall.spawn.Citadel;
import me.ryanhamshire.GriefPrevention.events.ClaimCreatedEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The Starter Journey: a dozen first steps that each pay a little. It is how money enters the server for new players
 * ($0 start; the store sells ranks and keys, never money): finishing it pays most of a first spawner. Steps count in any order; the sidebar
 * and /journey show the next one. Each pays once per player.
 */
public final class Journey implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    static final int STONE_GOAL = 64;
    private static final Set<Material> STONE = Set.of(Material.STONE, Material.DEEPSLATE, Material.COBBLESTONE, Material.COBBLED_DEEPSLATE,
            Material.TUFF, Material.GRANITE, Material.DIORITE, Material.ANDESITE, Material.NETHERRACK, Material.BLACKSTONE);

    /** A step: id (saved), what to do, a hint how, and the reward in whole dollars. */
    public record Step(String id, Material icon, String title, String how, int reward) {}

    public static final List<Step> STEPS = List.of(
            new Step("menu", Material.COMPASS, "Open the menu", "Type /menu: everything is in there", 100),
            new Step("leave", Material.ENDER_PEARL, "Leave the capital", "Walk into the portal inside the keep", 250),
            new Step("claim", Material.GOLDEN_SHOVEL, "Claim your land", "Golden shovel: right-click 2 corners", 750),
            new Step("mine", Material.STONE_PICKAXE, "Mine " + STONE_GOAL + " stone", "Any stone, deepslate, netherrack...", 250),
            new Step("diamond", Material.DIAMOND_ORE, "Find a diamond", "Mine a diamond ore (deep down, y -58)", 500),
            new Step("craft", Material.DIAMOND_PICKAXE, "Craft diamond gear", "Any diamond tool or armor piece", 500),
            new Step("sell", Material.HOPPER, "Sell to the server", "/sell hand or /sellgui: diamonds, gear...", 250),
            new Step("daily", Material.CLOCK, "Claim your daily reward", "Type /daily (every 20 hours)", 250),
            new Step("ah", Material.GOLD_INGOT, "Sell to players", "Hold an item: /ah sell <price>", 500),
            new Step("spawner", Material.SPAWNER, "Place a spawner", "Buy one in /shop: AFK income", 1500),
            new Step("heart", Material.LODESTONE, "Place a Fortress Heart", "Craft it (/recipes) or buy one on /ah", 1000));

    private final FortfallPlugin plugin;
    private final File file;
    private final YamlConfiguration data;

    public Journey(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "journey.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    public static int total() {
        return STEPS.stream().mapToInt(Step::reward).sum();
    }

    public boolean has(UUID player, String step) {
        return data.getStringList(player + ".done").contains(step);
    }

    public @Nullable Step next(UUID player) {
        return STEPS.stream().filter(s -> !has(player, s.id())).findFirst().orElse(null);
    }

    /** Marks a step done and pays it, once. Safe to call every time the action happens. */
    public void done(Player player, String id) {
        Step step = STEPS.stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow();
        UUID uuid = player.getUniqueId();
        if (has(uuid, id) || plugin.economy() == null) {
            return;
        }
        List<String> done = new java.util.ArrayList<>(data.getStringList(uuid + ".done"));
        done.add(id);
        data.set(uuid + ".done", done);
        save();
        plugin.hearts().untaxed(() -> plugin.economy().depositPlayer(player, step.reward())); // a gift: all of it to the player
        player.sendMessage(MM.deserialize("<gold><b>✔ Journey:</b></gold> <white>" + step.title() + "</white> <green>+" + plugin.economy().format(step.reward())
                + "</green> <gray>(" + done.size() + "/" + STEPS.size() + ")"));
        player.playSound(player, Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.6f);
        Step next = next(uuid);
        if (next == null) {
            Bukkit.broadcast(MM.deserialize("<gold>🏁 " + player.getName() + " finished the Starter Journey!"));
            plugin.cases().give(player, io.github.andrew_pavlov_ua.fortfall.cases.Cases.Type.COSMETIC, 1); // the end-of-questline prize
        } else {
            player.sendMessage(MM.deserialize("<gray>Next: <yellow>" + next.title() + "</yellow> (" + next.how() + ") <green>+" + plugin.economy().format(next.reward())));
        }
    }

    /** For the sidebar: "🧭 Claim your land +$750", or "" once the Journey is done. */
    public String sidebar(UUID player) {
        Step next = next(player);
        return next == null ? "" : "&e🧭 " + next.title() + " &a+$" + String.format("%,d", next.reward());
    }

    public void open(Player player) {
        UUID id = player.getUniqueId();
        long count = STEPS.stream().filter(s -> has(id, s.id())).count();
        Menu menu = new Menu(27, MM.deserialize("<dark_gray>Starter Journey (" + count + "/" + STEPS.size() + ")"));
        for (int i = 0; i < STEPS.size(); i++) {
            Step step = STEPS.get(i);
            boolean done = has(id, step.id());
            String progress = step.id().equals("mine") && !done ? "Progress: " + Math.min(STONE_GOAL, data.getInt(id + ".stone")) + "/" + STONE_GOAL : "";
            menu.set(i, Menu.item(done ? Material.LIME_DYE : step.icon(), (done ? "<green>✔ " : "<yellow>") + step.title(),
                    step.how(), progress, done ? "<green>Paid $" + String.format("%,d", step.reward()) : "<green>Reward: $" + String.format("%,d", step.reward())), p -> {});
        }
        menu.set(22, Menu.item(Material.GOLD_BLOCK, "<gold><b>$" + String.format("%,d", total()) + " in total",
                "Finish every step for most of", "your first spawner. Each step", "pays once, in any order."), p -> {});
        menu.back(p -> MainMenu.open(plugin, p));
        player.openInventory(menu.getInventory());
    }

    // ---------------------------------------------------------------- what counts

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLeave(PlayerChangedWorldEvent event) {
        if (Citadel.WORLD.equals(event.getFrom().getName())) {
            done(event.getPlayer(), "leave");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClaim(ClaimCreatedEvent event) {
        if (event.getCreator() instanceof Player player) {
            done(player, "claim");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Material type = event.getBlock().getType();
        Player player = event.getPlayer();
        if (type == Material.DIAMOND_ORE || type == Material.DEEPSLATE_DIAMOND_ORE) {
            done(player, "diamond");
        } else if (STONE.contains(type) && !has(player.getUniqueId(), "mine")) {
            String path = player.getUniqueId() + ".stone";
            int mined = data.getInt(path) + 1;
            data.set(path, mined); // saved with the next finished step; losing a few on a crash is harmless
            if (mined >= STONE_GOAL) {
                done(player, "mine");
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        Material result = event.getRecipe().getResult().getType();
        if (event.getWhoClicked() instanceof Player player && result.name().startsWith("DIAMOND_") && result != Material.DIAMOND_BLOCK) {
            done(player, "craft");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (event.getBlockPlaced().getType() == Material.SPAWNER) {
            done(event.getPlayer(), "spawner");
        } else if (plugin.items().of(event.getItemInHand()) == CustomItem.FORTRESS_HEART) {
            done(event.getPlayer(), "heart");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String[] words = event.getMessage().toLowerCase(java.util.Locale.ROOT).split(" +");
        if (words.length >= 3 && (words[0].equals("/ah") || words[0].equals("/auctionhouse")) && words[1].equals("sell")
                && !event.getPlayer().getInventory().getItemInMainHand().isEmpty() && !has(event.getPlayer().getUniqueId(), "ah")) {
            Player player = event.getPlayer();
            ItemStack held = player.getInventory().getItemInMainHand().clone();
            // only a real listing counts: AuctionHouse takes the item out of the hand (a bad price leaves it there)
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && !player.getInventory().getItemInMainHand().equals(held)) {
                    done(player, "ah");
                }
            }, 2L);
        }
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save journey.yml: " + exception.getMessage());
        }
    }
}
