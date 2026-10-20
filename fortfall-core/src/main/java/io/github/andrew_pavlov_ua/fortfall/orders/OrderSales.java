package io.github.andrew_pavlov_ua.fortfall.orders;

import com.donutorders.DonutOrders;
import com.donutorders.manager.OrderManager;
import com.donutorders.model.Order;
import com.donutorders.model.OrderStatus;
import com.donutorders.storage.StorageManager;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Selling (/sellgui, /sell) fills players' buy orders first, best price first, and only sells what's left to the
 * server. Only orders paying more than the server would count, never your own. DonutOrders does the delivery itself
 * (pays the seller, stores the items for the buyer), so its rules and messages stay the same.
 * Separate class so DonutOrders classes only load when it's installed.
 */
public final class OrderSales {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private OrderSales() {}

    /** One planned delivery: this many items to this order at its price. */
    public record Fill(UUID order, int amount, double pricePerItem) {}

    /**
     * Plans which orders take how many of this stack. claimed tracks items already planned per order, so several
     * stacks of the same item don't overfill one order.
     */
    public static List<Fill> plan(Player seller, ItemStack stack, double serverPrice, Map<UUID, Integer> claimed) {
        StorageManager storage = field("storageManager", StorageManager.class);
        if (storage == null) {
            return List.of();
        }
        List<Order> orders = storage.getAllActiveOrders().stream()
                .filter(o -> o.getStatus() == OrderStatus.ACTIVE && !o.getBuyerUUID().equals(seller.getUniqueId())
                        && o.getPricePerItem() > serverPrice && stack.isSimilar(o.getItemTemplate()))
                .sorted(Comparator.comparingDouble(Order::getPricePerItem).reversed())
                .toList();
        List<Fill> fills = new java.util.ArrayList<>();
        int left = stack.getAmount();
        for (Order order : orders) {
            int room = order.getAmountRemaining() - claimed.getOrDefault(order.getOrderId(), 0);
            int take = Math.min(left, room);
            if (take <= 0) {
                continue;
            }
            fills.add(new Fill(order.getOrderId(), take, order.getPricePerItem()));
            claimed.merge(order.getOrderId(), take, Integer::sum);
            left -= take;
            if (left == 0) {
                break;
            }
        }
        return fills;
    }

    /** Hands each planned part of the stack to DonutOrders. A failed delivery comes back to the seller's inventory. */
    public static void deliver(Player seller, ItemStack stack, List<Fill> fills) {
        OrderManager orders = field("orderManager", OrderManager.class);
        if (orders == null) {
            return;
        }
        for (Fill fill : fills) {
            orders.fulfillOrder(seller, fill.order(), new ItemStack[]{stack.asQuantity(fill.amount())}, (ok, message) -> {
                if (!ok && message != null) {
                    seller.sendMessage(DonutOrders.colorize(message));
                }
            });
        }
    }

    public static Map<UUID, Integer> newClaims() {
        return new HashMap<>();
    }

    /** DonutOrders keeps these in private fields with no getters (checked against 1.9.2). */
    private static <T> @Nullable T field(String name, Class<T> type) {
        DonutOrders donut = DonutOrders.getInstance();
        if (donut == null || !donut.isEnabled() || !donut.isPluginReady()) {
            return null;
        }
        try {
            Field field = DonutOrders.class.getDeclaredField(name);
            field.setAccessible(true);
            return type.cast(field.get(donut));
        } catch (ReflectiveOperationException | RuntimeException exception) {
            return null; // a DonutOrders update renamed it: selling just goes to the server, as before
        }
    }
}
