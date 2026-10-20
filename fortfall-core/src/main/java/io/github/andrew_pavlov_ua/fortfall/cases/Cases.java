package io.github.andrew_pavlov_ua.fortfall.cases;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.cosmetics.KillEffects;
import io.github.andrew_pavlov_ua.fortfall.items.CustomItem;
import io.github.andrew_pavlov_ua.fortfall.menus.MainMenu;
import io.github.andrew_pavlov_ua.fortfall.menus.Menu;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * Cases opened with keys. Keys are items, so they trade and sell on /ah. Where they come from: the end of the Starter
 * Journey (cosmetic), Heart upgrades (first time per level), Starfall wins, the top ranks' weekly kits, and the store
 * hook {@code /cases give} (console). The Rank case only comes from the store hook and its key is bound to the buyer.
 */
public final class Cases implements Listener, BasicCommand {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    public enum Type {
        COSMETIC("<light_purple>", "Cosmetic", Material.TRIAL_KEY, "Kill effects"),
        TREASURE("<gold>", "Treasure", Material.TRIAL_KEY, "Money, diamonds, netherite, spawners"),
        RAIDER("<red>", "Raider", Material.TRIAL_KEY, "Breach Charges, raid gear, custom weapons"),
        BRONZE_RANK("<#cd7f32>", "Bronze Rank", Material.OMINOUS_TRIAL_KEY, "A rank: mostly VIP, up to Legend"),
        SILVER_RANK("<#c0c0c0>", "Silver Rank", Material.OMINOUS_TRIAL_KEY, "A rank: VIP+ up to Overlord"),
        GOLD_RANK("<gold>", "Gold Rank", Material.OMINOUS_TRIAL_KEY, "A rank: Elite up to Emperor");

        final String color;
        final String title;
        final Material key;
        final String about;

        Type(String color, String title, Material key, String about) {
            this.color = color;
            this.title = title;
            this.key = key;
            this.about = about;
        }

        public boolean rank() {
            return name().endsWith("_RANK");
        }

        public String display() {
            return color + "<b>" + title + " Case</b>";
        }
    }

    /** One possible prize: its weight out of the case's total, an icon, and what it gives. */
    record Reward(int weight, Material icon, String label, Consumer<Player> give) {}

    private final FortfallPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private final NamespacedKey keyTag;
    private final NamespacedKey ownerTag;
    private final Map<Type, List<Reward>> rewards = new EnumMap<>(Type.class);
    private final Map<UUID, Roll> rolling = new HashMap<>();

    public Cases(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "cases.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
        this.keyTag = new NamespacedKey(plugin, "case_key");
        this.ownerTag = new NamespacedKey(plugin, "case_owner");
        defineRewards();
    }

    // ---------------------------------------------------------------- contents (weights add up to 100 per case; the Rank case to 1000)

    private void defineRewards() {
        rewards.put(Type.COSMETIC, List.of(
                effect(38, KillEffects.Effect.BLOOD), effect(27, KillEffects.Effect.SOULS), effect(18, KillEffects.Effect.LIGHTNING),
                effect(11, KillEffects.Effect.FIREWORK), effect(5, KillEffects.Effect.DRAGON),
                new Reward(1, Type.COSMETIC.key, "2 Cosmetic Keys", p -> give(p, Type.COSMETIC, 2))));
        rewards.put(Type.TREASURE, List.of(
                item(22, Material.DIAMOND, 16), money(18, 5000), item(14, Material.NETHERITE_SCRAP, 4), money(12, 10000),
                spawner(10, "zombie"), item(9, Material.DIAMOND_BLOCK, 2), money(7, 25000), item(5, Material.NETHERITE_INGOT, 2),
                new Reward(2, Type.RAIDER.key, "Raider Key", p -> give(p, Type.RAIDER, 1)), spawner(1, "blaze")));
        rewards.put(Type.RAIDER, List.of(
                custom(26, CustomItem.BREACH_CHARGE, 3), custom(20, CustomItem.REINFORCED_OBSIDIAN, 16), custom(14, CustomItem.CLAIM_ALARM, 2),
                oneOf(14, Material.IRON_CHESTPLATE, "a Raider armor piece", CustomItem.RAIDER_HELMET, CustomItem.RAIDER_CHESTPLATE,
                        CustomItem.RAIDER_LEGGINGS, CustomItem.RAIDER_BOOTS),
                oneOf(10, Material.DIAMOND_SWORD, "a custom weapon", CustomItem.BLOODFANG, CustomItem.STORMCALLER, CustomItem.WINDBLADE, CustomItem.FROSTBITE),
                oneOf(8, Material.DIAMOND_CHESTPLATE, "a Guardian armor piece", CustomItem.GUARDIAN_HELMET, CustomItem.GUARDIAN_CHESTPLATE,
                        CustomItem.GUARDIAN_LEGGINGS, CustomItem.GUARDIAN_BOOTS),
                custom(5, CustomItem.STAR_CHARGE, 2), custom(3, CustomItem.STAR_SHARD, 3)));
        // Rank cases, per mille. Pricier keys skip the low ranks and raise the odds at the top. A rank you already have pays keys instead.
        rewards.put(Type.BRONZE_RANK, List.of(rank(700, "vip", 1), rank(220, "vipplus", 1), rank(60, "elite", 1), rank(20, "legend", 1)));
        rewards.put(Type.SILVER_RANK, List.of(rank(450, "vipplus", 2), rank(300, "elite", 2), rank(150, "legend", 2), rank(80, "titan", 2),
                rank(20, "overlord", 2)));
        rewards.put(Type.GOLD_RANK, List.of(rank(350, "elite", 3), rank(300, "legend", 3), rank(200, "titan", 3), rank(110, "overlord", 3),
                rank(40, "emperor", 3)));
    }

    private Reward money(int weight, int amount) {
        return new Reward(weight, Material.SUNFLOWER, "$" + String.format("%,d", amount),
                p -> plugin.hearts().untaxed(() -> plugin.economy().depositPlayer(p, amount)));
    }

    private Reward item(int weight, Material material, int amount) {
        return new Reward(weight, material, amount + "× <lang:" + material.translationKey() + ">", p -> hand(p, ItemStack.of(material, amount)));
    }

    private Reward custom(int weight, CustomItem type, int amount) {
        return new Reward(weight, type.material(), amount + "× " + type.displayName(), p -> hand(p, plugin.items().create(type, amount)));
    }

    private Reward oneOf(int weight, Material icon, String label, CustomItem... options) {
        return new Reward(weight, icon, label, p -> hand(p, plugin.items().create(options[ThreadLocalRandom.current().nextInt(options.length)], 1)));
    }

    private Reward spawner(int weight, String mob) {
        return new Reward(weight, Material.SPAWNER, Character.toUpperCase(mob.charAt(0)) + mob.substring(1) + " Spawner",
                p -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "smartspawner give " + p.getName() + " " + mob + " 1"));
    }

    private Reward effect(int weight, KillEffects.Effect effect) {
        return new Reward(weight, effect.icon(), "Kill effect: " + effect.title(), p -> hand(p, plugin.killEffects().token(effect)));
    }

    /** A rank you don't have yet; if you already have it (or better), Treasure Keys instead (more from pricier cases). */
    private Reward rank(int weight, String group, int keysIfOwned) {
        String name = plugin.getConfig().getString("ranks." + group + ".name", group);
        Material icon = Material.matchMaterial(plugin.getConfig().getString("ranks." + group + ".icon", "NAME_TAG"));
        return new Reward(weight, icon == null ? Material.NAME_TAG : icon, name + " <gray>rank", p -> {
            if (p.hasPermission("group." + group)) {
                give(p, Type.TREASURE, keysIfOwned);
                p.sendMessage(MM.deserialize("<gray>You already have " + name + "<gray>, so you get " + keysIfOwned + " Treasure Key" + (keysIfOwned == 1 ? "" : "s") + " instead."));
            } else {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "lp user " + p.getUniqueId() + " parent add " + group);
            }
        });
    }

    static int total(List<Reward> list) {
        return list.stream().mapToInt(Reward::weight).sum();
    }

    Reward roll(Type type) {
        List<Reward> list = rewards.get(type);
        int pick = ThreadLocalRandom.current().nextInt(list.stream().mapToInt(Reward::weight).sum());
        for (Reward reward : list) {
            pick -= reward.weight();
            if (pick < 0) {
                return reward;
            }
        }
        return list.getLast();
    }

    // ---------------------------------------------------------------- keys

    public ItemStack key(Type type, int amount, @Nullable OfflinePlayer boundTo) {
        List<String> lore = new ArrayList<>(List.of(type.about, "", "Right-click to open the case,", "or open it from /cases."));
        lore.add(boundTo == null ? "<gray>Tradeable: sell it on /ah." : "<red>Bound to " + boundTo.getName() + ": only they can open it.");
        ItemStack key = Menu.item(type.key, type.color + "🗝 " + type.title + " Key", lore.toArray(String[]::new));
        key.setAmount(amount);
        key.editMeta(meta -> {
            meta.setEnchantmentGlintOverride(true);
            meta.getPersistentDataContainer().set(keyTag, PersistentDataType.STRING, type.name());
            if (boundTo != null) {
                meta.getPersistentDataContainer().set(ownerTag, PersistentDataType.STRING, boundTo.getUniqueId().toString());
            }
        });
        return key;
    }

    /** Gives keys to an online player now, or keeps them until they log in. Rank keys are always bound to the receiver. */
    public void give(OfflinePlayer target, Type type, int amount) {
        Player online = target.getPlayer();
        plugin.getLogger().info("Keys: " + amount + "x " + type.title + " for " + target.getName() + (online == null ? " (queued until they join)" : "")); // an audit trail for store deliveries
        if (online == null) {
            String path = "pending." + target.getUniqueId() + "." + type.name();
            data.set(path, data.getInt(path) + amount);
            save();
            return;
        }
        hand(online, key(type, amount, type.rank() ? online : null));
        online.sendMessage(MM.deserialize("<green>+ " + amount + " " + type.color + type.title + " Key" + (amount == 1 ? "" : "s") + "<green>! Open: /cases"));
        online.playSound(online, Sound.BLOCK_TRIAL_SPAWNER_EJECT_ITEM, 1f, 1.2f);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        var pending = data.getConfigurationSection("pending." + event.getPlayer().getUniqueId());
        if (pending == null) {
            return;
        }
        data.set("pending." + event.getPlayer().getUniqueId(), null);
        save();
        for (String name : pending.getKeys(false)) {
            try {
                give(event.getPlayer(), Type.valueOf(name), pending.getInt(name));
            } catch (IllegalArgumentException retired) {
                plugin.getLogger().warning("Dropped " + pending.getInt(name) + " pending key(s) of a case that no longer exists: " + name);
            }
        }
    }

    /** Heart upgrades pay keys, once per level per player (so losing a level and re-upgrading pays nothing). */
    public void heartUpgraded(Player player, int level) {
        String path = "heart-level." + player.getUniqueId();
        if (level <= data.getInt(path, 1)) {
            return;
        }
        data.set(path, level);
        save();
        switch (level) {
            case 2 -> give(player, Type.TREASURE, 1);
            case 3 -> {
                give(player, Type.TREASURE, 1);
                give(player, Type.RAIDER, 1);
            }
            case 4 -> {
                give(player, Type.TREASURE, 2);
                give(player, Type.RAIDER, 1);
                give(player, Type.COSMETIC, 1);
            }
            default -> {
                give(player, Type.TREASURE, 3);
                give(player, Type.RAIDER, 2);
                give(player, Type.COSMETIC, 1);
            }
        }
    }

    private @Nullable Type typeOf(@Nullable ItemStack item) {
        String name = item == null ? null : item.getPersistentDataContainer().get(keyTag, PersistentDataType.STRING);
        try {
            return name == null ? null : Type.valueOf(name);
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }

    // ---------------------------------------------------------------- opening

    @EventHandler
    public void onUseKey(PlayerInteractEvent event) {
        Type type = typeOf(event.getItem());
        if (type == null || event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        event.setCancelled(true); // never into a vault block or anything else
        if (event.getAction().isRightClick()) {
            open(event.getPlayer(), type);
        }
    }

    /** A case vault at spawn was clicked: open it with a key from the inventory, or show what's inside. */
    public void use(Player player, Type type) {
        if (countKeys(player, type) > 0) {
            open(player, type);
        } else {
            preview(player, type);
            player.sendMessage(MM.deserialize("<gray>No " + type.color + type.title + " Key<gray> yet. " + (type.rank()
                    ? "Rank keys come from the store only." : "Keys: Heart upgrades, Starfall, the Journey, top-rank kits or /ah.")));
        }
    }

    /** Takes one key of that type from the inventory and starts the roll. */
    void open(Player player, Type type) {
        if (rolling.containsKey(player.getUniqueId())) {
            return;
        }
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (ItemStack stack : contents) {
            if (typeOf(stack) != type) {
                continue;
            }
            String owner = stack.getPersistentDataContainer().get(ownerTag, PersistentDataType.STRING);
            if (owner != null && !owner.equals(player.getUniqueId().toString())) {
                continue; // someone else's bound key
            }
            stack.subtract();
            new Roll(player, type).start();
            return;
        }
        player.sendMessage(MM.deserialize("<red>You need a " + type.color + type.title + " Key<red>. " + (type.rank()
                ? "Rank keys come from the store only." : "Get one from Heart upgrades, Starfall, the Journey, top-rank kits or /ah.")));
    }

    /** The spinning row: prizes slide left past the pointer, slowing down, and stop on the prize rolled at the start. */
    private final class Roll implements InventoryHolder {
        private static final int STEPS = 34;
        private final Player player;
        private final Type type;
        private final Reward prize;
        private final List<Reward> strip = new ArrayList<>();
        private final Inventory inventory;
        private int step;
        private boolean given;

        Roll(Player player, Type type) {
            this.player = player;
            this.type = type;
            this.prize = roll(type);
            for (int i = 0; i < STEPS + 9; i++) {
                strip.add(i == STEPS + 4 ? prize : roll(type));
            }
            this.inventory = Bukkit.createInventory(this, 27, MM.deserialize("<dark_gray>Opening " + type.title + " Case..."));
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }

        void start() {
            rolling.put(player.getUniqueId(), this);
            ItemStack pane = Menu.item(Material.GRAY_STAINED_GLASS_PANE, " ");
            for (int slot = 0; slot < 27; slot++) {
                inventory.setItem(slot, pane);
            }
            inventory.setItem(4, Menu.item(Material.HOPPER, "<yellow>▼"));
            inventory.setItem(22, Menu.item(Material.LIGHTNING_ROD, "<yellow>▲"));
            draw();
            player.openInventory(inventory);
            tick();
        }

        private void draw() {
            for (int i = 0; i < 9; i++) {
                Reward reward = strip.get(step + i);
                inventory.setItem(9 + i, Menu.item(reward.icon(), "<white>" + reward.label(), chance(type, reward)));
            }
        }

        private void tick() {
            if (given) {
                return;
            }
            if (step >= STEPS) {
                finish();
                return;
            }
            step++;
            draw();
            player.playSound(player, Sound.UI_BUTTON_CLICK, 0.6f, 1.5f + step / 60f);
            plugin.getServer().getScheduler().runTaskLater(plugin, this::tick, 1 + step / 5); // slows down near the end
        }

        void finish() {
            if (given) {
                return;
            }
            given = true;
            rolling.remove(player.getUniqueId());
            prize.give().accept(player);
            player.sendMessage(MM.deserialize("<gold>🗝 " + type.display() + "<gold>: you won <white>" + prize.label() + "</white>!"));
            player.playSound(player, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.2f);
            if (prize.weight() * 100 / total(rewards.get(type)) <= 5) {
                Bukkit.broadcast(MM.deserialize("<gold>🗝 " + player.getName() + " opened a " + type.display() + "<gold> and won <white>" + prize.label() + "</white>!"));
            }
        }
    }

    /** Closing the window early skips the animation; the prize was decided when the key was used. */
    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder(false) instanceof Roll roll) {
            roll.finish();
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder(false) instanceof Roll) {
            event.setCancelled(true);
        }
    }

    /** "16× Diamond: 22%" lines for a case, for the store menu. */
    public List<String> odds(Type type) {
        return rewards.get(type).stream().map(reward -> "<white>" + reward.label() + "<gray>: " + chance(type, reward)
                .replace("<gray>Chance: <yellow>", "<yellow>")).toList();
    }

    private String chance(Type type, Reward reward) {
        double percent = reward.weight() * 100.0 / total(rewards.get(type));
        return "<gray>Chance: <yellow>" + (percent >= 1 ? String.valueOf(Math.round(percent)) : String.format(Locale.ROOT, "%.1f", percent)) + "%";
    }

    // ---------------------------------------------------------------- menus

    public void openMenu(Player player) {
        Menu menu = new Menu(36, MM.deserialize("<dark_gray>Cases"));
        Type[] types = Type.values();
        for (int i = 0; i < types.length; i++) {
            Type type = types[i];
            int keys = countKeys(player, type);
            String source = switch (type) {
                case COSMETIC -> "Keys: finish the Journey, Heart level 4+, /ah";
                case TREASURE -> "Keys: Heart upgrades, Starfall, top-rank kits, /ah";
                case RAIDER -> "Keys: Heart level 3+, top-rank kits, /ah";
                case BRONZE_RANK, SILVER_RANK, GOLD_RANK -> "Keys: store only (" + plugin.getConfig().getString("store.prices." + type.name().toLowerCase(Locale.ROOT), "?")
                        + "), bound to the buyer";
            };
            int[] slots = {10, 11, 12, 14, 15, 16}; // reward cases left, rank cases right
            menu.set(slots[i], Menu.item(type.rank() ? Material.OMINOUS_TRIAL_KEY : Material.VAULT, type.display(), type.about, source, "",
                    "Your keys: <white>" + keys, "<yellow>Left-click: see what's inside", keys > 0 ? "<green>Right-click: open one" : "<gray>Right-click: open (needs a key)"),
                    (p, click) -> {
                        if (click == ClickType.RIGHT || click == ClickType.SHIFT_RIGHT) {
                            open(p, type);
                        } else {
                            preview(p, type);
                        }
                    });
        }
        menu.back(p -> MainMenu.open(plugin, p));
        player.openInventory(menu.getInventory());
    }

    private void preview(Player player, Type type) {
        List<Reward> list = rewards.get(type);
        Menu menu = new Menu(list.size() + 9, MM.deserialize("<dark_gray>" + type.title + " Case: rewards"));
        for (int i = 0; i < list.size(); i++) {
            Reward reward = list.get(i);
            menu.set(i, Menu.item(reward.icon(), "<white>" + reward.label(), chance(type, reward)), p -> {});
        }
        menu.back(this::openMenu);
        player.openInventory(menu.getInventory());
    }

    private int countKeys(Player player, Type type) {
        int count = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (typeOf(stack) == type) {
                count += stack.getAmount();
            }
        }
        return count;
    }

    // ---------------------------------------------------------------- command

    /** /cases (menu); /cases give <player> <type> [amount] for staff and the store (console). */
    @Override
    public void execute(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        if (args.length >= 3 && args[0].equalsIgnoreCase("give") && stack.getSender().hasPermission("fortfall.admin")) {
            OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);
            Type type;
            try {
                type = Type.valueOf(args[2].toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException unknown) {
                stack.getSender().sendPlainMessage("Case types: cosmetic, treasure, raider, bronze_rank, silver_rank, gold_rank");
                return;
            }
            int amount;
            try {
                amount = args.length >= 4 ? Math.max(1, Integer.parseInt(args[3])) : 1;
            } catch (NumberFormatException notANumber) {
                stack.getSender().sendPlainMessage("The amount must be a whole number.");
                return;
            }
            if (target == null) {
                stack.getSender().sendPlainMessage("No player with that name has played here.");
                return;
            }
            give(target, type, amount);
            stack.getSender().sendPlainMessage("Gave " + amount + " " + type.title + " key(s) to " + target.getName() + (target.isOnline() ? "." : " (delivered when they join)."));
            return;
        }
        if (stack.getExecutor() instanceof Player player) {
            openMenu(player);
        } else {
            stack.getSender().sendPlainMessage("/cases give <player> <cosmetic|treasure|raider|bronze_rank|silver_rank|gold_rank> [amount]");
        }
    }

    @Override
    public @NotNull Collection<String> suggest(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        if (!stack.getSender().hasPermission("fortfall.admin")) {
            return List.of();
        }
        return switch (args.length) {
            case 0, 1 -> List.of("give");
            case 2 -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
            case 3 -> List.of("cosmetic", "treasure", "raider", "bronze_rank", "silver_rank", "gold_rank");
            default -> List.of();
        };
    }

    /** Hand items over, dropping what doesn't fit. */
    private static void hand(Player player, ItemStack item) {
        player.getInventory().addItem(item).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save cases.yml: " + exception.getMessage());
        }
    }
}
