package io.github.andrew_pavlov_ua.fortfall.menus;

import com.earth2me.essentials.Essentials;
import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.github.andrew_pavlov_ua.fortfall.orders.OrderSales.Fill;

/**
 * /sellgui (and the SELL kiosk, /menu → Sell): put items in the top 5 rows; the button shows what each one sells for
 * and the total. Click SELL (or just close) to sell. Each item first fills players' buy orders that pay more than the
 * server, best price first (OrderSales); what's left sells at the /worth price. Anything nobody buys goes back to the
 * player, named, with a hint where to sell it instead.
 */
public final class SellMenu implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    static final int ITEM_SLOTS = 45;
    private static final int SELL_SLOT = 49;

    private static final class Holder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }

    private static SellMenu instance; // one listener per plugin; open() is called from command lambdas
    private final FortfallPlugin plugin;

    public SellMenu(FortfallPlugin plugin) {
        this.plugin = plugin;
        instance = this;
    }

    public static void open(Player player) {
        Holder holder = new Holder();
        holder.inventory = Bukkit.createInventory(holder, 54, MM.deserialize("<dark_gray>Sell: put items in, then click SELL"));
        ItemStack filler = Menu.item(Material.BLACK_STAINED_GLASS_PANE, "<dark_gray>Sell items above");
        for (int slot = ITEM_SLOTS; slot < 54; slot++) {
            holder.inventory.setItem(slot, filler);
        }
        instance.refresh(holder.inventory);
        player.openInventory(holder.inventory);
    }

    /**
     * Price of one item, or null if it can't be sold here: no /worth price, a custom item, or enchanted/damaged gear
     * (villagers sell enchanted diamond gear for farmed emeralds, so only clean crafted gear counts as crafting work).
     */
    private @Nullable BigDecimal price(ItemStack stack) {
        BigDecimal base = basePrice(stack);
        return base == null ? null : BigDecimal.valueOf(plugin.market().price(stack.getType(), base.doubleValue()));
    }

    /** Balances stay whole dollars: a sale pays its total rounded down (64 stone at $0.05 = $3). */
    static BigDecimal payout(BigDecimal total) {
        return total.setScale(0, java.math.RoundingMode.FLOOR);
    }

    /** Full /worth price before the market moves it (null if it can't be sold here). */
    private @Nullable BigDecimal basePrice(ItemStack stack) {
        Essentials essentials = Bukkit.getPluginManager().getPlugin("Essentials") instanceof Essentials e ? e : null;
        if (plugin.economy() == null || essentials == null || plugin.items().of(stack) != null || !stack.getEnchantments().isEmpty()
                || stack.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable damage && damage.hasDamage()) {
            return null;
        }
        BigDecimal price = essentials.getWorth().getPrice(essentials, stack);
        return price == null || price.signum() <= 0 ? null : price;
    }

    /** /market: every item the server buys, with today's price and how far the market moved it. */
    public static void openPrices(Player player) {
        openPrices(player, 0);
    }

    private static void openPrices(Player player, int page) {
        Economy economy = instance.plugin.economy();
        List<Material> sellable = new ArrayList<>();
        for (Material material : Material.values()) {
            if (material.isItem() && !material.isAir() && !material.isLegacy() && instance.basePrice(ItemStack.of(material)) != null) {
                sellable.add(material);
            }
        }
        sellable.sort(java.util.Comparator.comparingDouble((Material m) -> instance.basePrice(ItemStack.of(m)).doubleValue()).reversed());
        int pages = Math.max(1, (sellable.size() + 44) / 45);
        int shown = Math.clamp(page, 0, pages - 1);
        Menu menu = new Menu(54, MM.deserialize("<dark_gray>Market: what the server buys (" + (shown + 1) + "/" + pages + ")"));
        int slot = 0;
        for (Material material : sellable.subList(shown * 45, Math.min(sellable.size(), shown * 45 + 45))) {
            double base = instance.basePrice(ItemStack.of(material)).doubleValue();
            int change = instance.plugin.market().percent(material);
            String now = format(economy, instance.plugin.market().price(material, base));
            menu.set(slot++, Menu.item(material, "<white><lang:" + material.translationKey() + ">",
                    change == 0 ? "<green>" + now + " each <gray>(full price)" : "<yellow>" + now + " each <red>(" + change + "%)",
                    change == 0 ? "" : "Full price " + format(economy, base) + ", recovering",
                    "", "Sold a lot lately = cheaper for a while.", "Sell: /sell hand, /sell all, /sellgui"), p -> {});
        }
        if (shown > 0) {
            menu.set(48, Menu.item(Material.ARROW, "<yellow>« Previous page"), p -> openPrices(p, shown - 1));
        }
        if (shown < pages - 1) {
            menu.set(50, Menu.item(Material.ARROW, "<yellow>Next page »", "Cheaper items"), p -> openPrices(p, shown + 1));
        }
        menu.back(p -> MainMenu.open(instance.plugin, p));
        player.openInventory(menu.getInventory());
    }

    /** Redraws the SELL button: one line per kind of item with its price, then the total. */
    private void refresh(Inventory inventory) {
        Economy economy = plugin.economy();
        Map<String, BigDecimal> sold = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        List<String> unsellable = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        Map<java.util.UUID, Integer> claims = new java.util.HashMap<>();
        Player viewer = inventory.getViewers().isEmpty() ? null : (Player) inventory.getViewers().getFirst();
        for (int slot = 0; slot < ITEM_SLOTS; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            String name = MM.serialize(stack.effectiveName()); // vanilla names stay <lang:...> tags: the client translates them
            BigDecimal price = price(stack);
            for (Fill fill : viewer == null ? List.<Fill>of() : fills(viewer, stack, price, claims)) {
                BigDecimal paid = BigDecimal.valueOf(fill.pricePerItem() * fill.amount());
                sold.merge(name + " <aqua>(buy order)</aqua>", paid, BigDecimal::add);
                counts.merge(name + " <aqua>(buy order)</aqua>", fill.amount(), Integer::sum);
                total = total.add(paid);
                stack = stack.asQuantity(stack.getAmount() - fill.amount());
            }
            if (stack.getAmount() <= 0) {
                continue;
            }
            if (price == null) {
                if (!unsellable.contains(name)) {
                    unsellable.add(name);
                }
                continue;
            }
            BigDecimal value = price.multiply(BigDecimal.valueOf(stack.getAmount()));
            int change = plugin.market().percent(stack.getType());
            if (change != 0) {
                name = name + " <gray>(" + change + "% market)</gray>";
            }
            sold.merge(name, value, BigDecimal::add);
            counts.merge(name, stack.getAmount(), Integer::sum);
            total = total.add(value);
        }
        List<String> lore = new ArrayList<>();
        if (sold.isEmpty() && unsellable.isEmpty()) {
            lore.add("Put items in the slots above.");
            lore.add("Prices: /worth while holding an item.");
        }
        sold.forEach((name, value) -> lore.add("<white>" + counts.get(name) + "× " + name + " <gray>→ <green>" + format(economy, value.doubleValue())));
        unsellable.forEach(name -> lore.add("<red>✗ " + name + " <gray>(no server price or buy order: try /ah)"));
        lore.add("");
        lore.add(total.signum() > 0 ? "<yellow>Click to sell, or just close" : "<gray>Nothing to sell yet");
        if (lore.size() > 22) { // keep the tooltip on screen
            int hidden = lore.size() - 21;
            lore.subList(19, lore.size() - 2).clear();
            lore.add(19, "<gray>…and " + hidden + " more");
        }
        inventory.setItem(SELL_SLOT, Menu.item(total.signum() > 0 ? Material.EMERALD_BLOCK : Material.GRAY_DYE,
                "<green><b>SELL for " + format(economy, payout(total).doubleValue()), lore.toArray(String[]::new)));
    }

    private static String format(@Nullable Economy economy, double amount) {
        return economy == null ? String.valueOf(amount) : economy.format(amount);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder(false) instanceof Holder) || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Inventory top = event.getInventory();
        boolean bottomRow = event.getClickedInventory() == top && event.getSlot() >= ITEM_SLOTS;
        if (bottomRow || event.getAction() == org.bukkit.event.inventory.InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true); // the button row is not storage (and double-click must not grab the filler)
        }
        if (bottomRow && event.getSlot() == SELL_SLOT) {
            sell(player, top);
        }
        Bukkit.getScheduler().runTask(plugin, () -> refresh(top)); // after the click has moved the items
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getInventory().getHolder(false) instanceof Holder)) {
            return;
        }
        if (event.getRawSlots().stream().anyMatch(slot -> slot >= ITEM_SLOTS && slot < 54)) {
            event.setCancelled(true);
        }
        Inventory top = event.getInventory();
        Bukkit.getScheduler().runTask(plugin, () -> refresh(top));
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder(false) instanceof Holder && event.getPlayer() instanceof Player player) {
            sell(player, event.getInventory());
            event.getInventory().clear();
        }
    }

    /** Sells every priced item in the top rows, hands the rest back, and says exactly what happened. */
    private void sell(Player player, Inventory inventory) {
        List<ItemStack> unsold = sellSlots(player, inventory, 0, ITEM_SLOTS);
        for (int slot = 0; slot < ITEM_SLOTS; slot++) {
            inventory.setItem(slot, null); // before giving anything back, so nothing can be returned twice
        }
        player.getInventory().addItem(unsold.toArray(ItemStack[]::new))
                .values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        if (!unsold.isEmpty()) {
            tellUnsold(player, unsold, "Returned");
        }
        refresh(inventory);
    }

    /** /sell hand: the stack in your main hand. */
    public static void sellHand(Player player) {
        int slot = player.getInventory().getHeldItemSlot();
        List<ItemStack> unsold = instance.sellSlots(player, player.getInventory(), slot, slot + 1);
        if (!unsold.isEmpty()) {
            instance.tellUnsold(player, unsold, "Can't sell");
        } else if (player.getInventory().getItemInMainHand().isEmpty() && !instance.soldSomething) {
            player.sendMessage(MM.deserialize("<gray>Hold the item you want to sell."));
        }
    }

    /** /sell all: everything in your inventory that has a price; the rest stays where it is. */
    public static void sellAll(Player player) {
        instance.sellSlots(player, player.getInventory(), 0, 36);
        if (!instance.soldSomething) {
            player.sendMessage(MM.deserialize("<gray>Nothing in your inventory has a server price or a buy order. See /guide → Money."));
        }
    }

    private boolean soldSomething;

    /** Sells and removes the priced stacks in [from, to); returns the unpriced ones (left in place). */
    private List<ItemStack> sellSlots(Player player, Inventory inventory, int from, int to) {
        Economy economy = plugin.economy();
        BigDecimal total = BigDecimal.ZERO;
        int sold = 0;
        List<ItemStack> unsold = new ArrayList<>();
        List<Runnable> marketMoves = new ArrayList<>();
        List<Runnable> deliveries = new ArrayList<>();
        Map<java.util.UUID, Integer> claims = new java.util.HashMap<>();
        int toOrders = 0;
        double orderTotal = 0;
        for (int slot = from; slot < to; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            BigDecimal price = price(stack);
            List<Fill> fills = fills(player, stack, price, claims);
            if (!fills.isEmpty()) { // best-paying buy orders first
                ItemStack offered = stack.clone();
                deliveries.add(() -> io.github.andrew_pavlov_ua.fortfall.orders.OrderSales.deliver(player, offered, fills));
                int filled = fills.stream().mapToInt(Fill::amount).sum();
                toOrders += filled;
                orderTotal += fills.stream().mapToDouble(f -> f.pricePerItem() * f.amount()).sum();
                stack = stack.asQuantity(stack.getAmount() - filled);
                inventory.setItem(slot, stack.getAmount() > 0 ? stack : null);
                if (stack.getAmount() <= 0) {
                    continue;
                }
            }
            if (price == null) {
                unsold.add(stack);
                continue;
            }
            total = total.add(price.multiply(BigDecimal.valueOf(stack.getAmount())));
            sold += stack.getAmount();
            ItemStack taken = stack.clone();
            marketMoves.add(() -> plugin.market().sold(taken.getType(), basePrice(taken).doubleValue(), taken.getAmount()));
            inventory.setItem(slot, null);
        }
        marketMoves.forEach(Runnable::run); // after pricing, so one sale is priced as shown on the SELL button
        deliveries.forEach(Runnable::run);
        if (toOrders > 0) {
            player.sendMessage(MM.deserialize("<aqua>Sent " + toOrders + " item" + (toOrders == 1 ? "" : "s") + " to players' buy orders for <b>"
                    + economy.format(orderTotal) + "</b></aqua> <gray>(paid by the orders, best price first)."));
        }
        soldSomething = sold > 0 || toOrders > 0;
        if (sold > 0) {
            plugin.journey().done(player, "sell");
            double paid = payout(total).doubleValue();
            if (paid > 0) {
                economy.depositPlayer(player, paid);
            }
            player.sendMessage(MM.deserialize("<green>Sold " + sold + " item" + (sold == 1 ? "" : "s") + " for <b>" + economy.format(paid) + "</b>."
                    + (paid == 0 ? " <gray>(cheap blocks pay in bulk: a stack of stone is about $3)" : "")));
            player.playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
        }
        return unsold;
    }

    /** Buy orders that would take part of this stack, if DonutOrders is running. Only orders above the server price. */
    private List<Fill> fills(Player player, ItemStack stack, @Nullable BigDecimal serverPrice, Map<java.util.UUID, Integer> claims) {
        if (!plugin.getServer().getPluginManager().isPluginEnabled("DonutOrders")) {
            return List.of();
        }
        return io.github.andrew_pavlov_ua.fortfall.orders.OrderSales.plan(player, stack, serverPrice == null ? 0 : serverPrice.doubleValue(), claims);
    }

    private void tellUnsold(Player player, List<ItemStack> unsold, String verb) {
        Component names = Component.join(net.kyori.adventure.text.JoinConfiguration.commas(true),
                unsold.stream().map(ItemStack::effectiveName).distinct().toList());
        player.sendMessage(Component.text(verb + " (no server price or buy order for it): ", NamedTextColor.GRAY).append(names.color(NamedTextColor.WHITE))
                .append(Component.text(". Sell those to players on /ah.", NamedTextColor.GRAY)).decoration(TextDecoration.ITALIC, false));
    }
}
