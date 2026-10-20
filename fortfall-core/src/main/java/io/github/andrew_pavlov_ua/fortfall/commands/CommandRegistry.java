package io.github.andrew_pavlov_ua.fortfall.commands;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.menus.GuideMenu;
import io.github.andrew_pavlov_ua.fortfall.menus.KitsMenu;
import io.github.andrew_pavlov_ua.fortfall.menus.StatsMenu;
import io.github.andrew_pavlov_ua.fortfall.menus.MainMenu;
import io.github.andrew_pavlov_ua.fortfall.menus.RanksMenu;
import io.github.andrew_pavlov_ua.fortfall.menus.RecipesMenu;
import io.github.andrew_pavlov_ua.fortfall.menus.ShopMenu;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

public final class CommandRegistry {

    private CommandRegistry() {}

    public static void registerAll(FortfallPlugin plugin) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            Commands commands = event.registrar();
            commands.register("menu", "Everything in one place", playerOnly("fortfall.menu", player -> MainMenu.open(plugin, player)));
            commands.register("guide", "How the server works", playerOnly("fortfall.menu", player -> GuideMenu.open(plugin, player)));
            commands.register("titles", "Your titles", playerOnly("fortfall.menu", player -> plugin.titles().openMenu(player)));
            commands.register("shop", "Buy FORTFALL items", playerOnly("fortfall.shop", player -> ShopMenu.open(plugin, player)));
            commands.register("ranks", "Get a rank", playerOnly("fortfall.ranks", player -> RanksMenu.open(plugin, player)));
            commands.register("recipes", "How to craft FORTFALL items", playerOnly("fortfall.recipes", player -> RecipesMenu.open(plugin, player)));
            commands.register("friend", "Friends share claims and can't hurt each other", List.of("friends"), plugin.friends());
            commands.register("bounty", "Put a price on a player's head", List.of("bounties"), plugin.bounties());
            // Replaces Essentials' /sell (disabled in its config), so every way of selling uses the same rules as /sellgui.
            commands.register("sell", "Sell to the server: /sell hand, /sell all, or /sell for the window", (stack, args) -> {
                if (!(stack.getExecutor() instanceof org.bukkit.entity.Player player)) {
                    stack.getSender().sendPlainMessage("Players only.");
                } else if (args.length == 0) {
                    io.github.andrew_pavlov_ua.fortfall.menus.SellMenu.open(player);
                } else if (args[0].equalsIgnoreCase("hand")) {
                    io.github.andrew_pavlov_ua.fortfall.menus.SellMenu.sellHand(player);
                } else if (args[0].equalsIgnoreCase("all") || args[0].equalsIgnoreCase("inventory")) {
                    io.github.andrew_pavlov_ua.fortfall.menus.SellMenu.sellAll(player);
                } else {
                    player.sendRichMessage("<gray>/sell hand · /sell all · /sell (opens the sell window)");
                }
            });
            commands.register("clan", "Clans: allies, clan chat, top clans", List.of("clans", "c"), plugin.clans());
            commands.register("cc", "Clan chat: /cc <message>", (stack, args) -> {
                if (stack.getExecutor() instanceof org.bukkit.entity.Player player) {
                    plugin.clans().execute(stack, args.length == 0 ? new String[]{"chat"} : java.util.stream.Stream.concat(java.util.stream.Stream.of("chat"),
                            java.util.Arrays.stream(args)).toArray(String[]::new));
                }
            });
            commands.register("storethanks", "Store hook: thank a buyer and fill the community goal", plugin.supporters());
            commands.register("store", "The server store", List.of("donate"),
                    playerOnly("fortfall.menu", player -> io.github.andrew_pavlov_ua.fortfall.store.StoreMenu.open(plugin, player)));
            commands.register("vote", "Vote for the server and get rewards", List.of("votes"),
                    playerOnly("fortfall.menu", player -> plugin.votes().open(player)));
            commands.register("cases", "Cases and keys", List.of("crates", "keys"), plugin.cases());
            commands.register("journey", "Your Starter Journey: first steps that pay", List.of("quests", "start"),
                    playerOnly("fortfall.menu", player -> plugin.journey().open(player)));
            commands.register("market", "Today's server prices", List.of("prices"),
                    playerOnly("fortfall.menu", io.github.andrew_pavlov_ua.fortfall.menus.SellMenu::openPrices));
            commands.register("killeffects", "Buy and equip kill effects", List.of("cosmetics"),
                    playerOnly("fortfall.menu", player -> plugin.killEffects().open(player)));
            commands.register("sellgui", "Sell a whole inventory of items at once", List.of("sellall"),
                    playerOnly("fortfall.menu", io.github.andrew_pavlov_ua.fortfall.menus.SellMenu::open));
            commands.register("pwarp", "Player warps: visit players' shops and bases", List.of("pwarps", "playerwarp"), plugin.playerWarps());
            commands.register("stats", "Your stats, or another player's", new BasicCommand() {
                @Override
                public void execute(@NotNull CommandSourceStack stack, @NotNull String[] args) {
                    if (!(stack.getExecutor() instanceof Player player)) {
                        stack.getSender().sendPlainMessage("Players only.");
                        return;
                    }
                    org.bukkit.OfflinePlayer target = args.length == 0 ? player : org.bukkit.Bukkit.getOfflinePlayerIfCached(args[0]);
                    if (target == null) {
                        player.sendPlainMessage("Nobody with that name has played here.");
                    } else {
                        StatsMenu.open(plugin, player, target);
                    }
                }

                @Override
                public @NotNull java.util.Collection<String> suggest(@NotNull CommandSourceStack stack, @NotNull String[] args) {
                    return org.bukkit.Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
                }

                @Override
                public @Nullable String permission() {
                    return "fortfall.menu";
                }
            });
            commands.register("heart", "Your Fortress Heart's panel, from anywhere", List.of("base"), playerOnly("fortfall.menu", player -> {
                var here = plugin.hearts().heartAt(player.getLocation()); // standing in one of your claims: that claim's Heart
                var heart = here != null && here.owner.equals(player.getUniqueId()) ? here : plugin.hearts().store().of(player.getUniqueId());
                if (heart == null) {
                    player.sendMessage(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(
                            "<gray>You have no Fortress Heart yet. Craft one (/recipes) or buy one on /ah, then place it in your claim."));
                } else {
                    io.github.andrew_pavlov_ua.fortfall.heart.HeartMenu.open(plugin, plugin.hearts(), player, heart);
                }
            }));
            commands.register("kits", "Claim your kits", playerOnly("fortfall.menu", player -> KitsMenu.open(plugin, player)));
            commands.register("daily", "Claim your daily reward", playerOnly("fortfall.menu", player -> plugin.daily().claim(player)));
            commands.register("fortfall", "FORTFALL admin", new FortfallCommand(plugin));
        });
    }

    private static BasicCommand playerOnly(String permission, Consumer<Player> action) {
        return new BasicCommand() {
            @Override
            public void execute(@NotNull CommandSourceStack stack, @NotNull String[] args) {
                if (stack.getExecutor() instanceof Player player) {
                    action.accept(player);
                } else {
                    stack.getSender().sendPlainMessage("Players only.");
                }
            }

            @Override
            public @Nullable String permission() {
                return permission;
            }
        };
    }
}
