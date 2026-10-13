package io.github.andrew_pavlov_ua.fortfall.orders;

import com.donutorders.DonutOrders;
import com.donutorders.manager.ChatInputHandler;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * DonutOrders asks for amount and price in chat. When it starts doing that, this shows a dialog with both fields instead
 * (a Floodgate form for Bedrock players) and passes the answers to DonutOrders' own chat-input handler.
 * Typing in chat still works.
 */
public final class OrderDialog implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build();

    private final JavaPlugin plugin;

    public OrderDialog(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClick(InventoryClickEvent event) {
        ChatInputHandler input = chatInput();
        ItemStack clicked = event.getCurrentItem();
        if (input == null || !(event.getWhoClicked() instanceof Player player) || clicked == null || clicked.isEmpty()
                || input.hasPendingSession(player.getUniqueId())
                || PlainTextComponentSerializer.plainText().serialize(clicked.effectiveName()).contains("ꜱᴇᴀʀᴄʜ")) {
            return; // the search button asks for a search term, not amount and price
        }
        ItemStack item = clicked.asOne();
        // DonutOrders closes the menu and opens a chat session in its own click handler; check right after.
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && input.hasPendingSession(player.getUniqueId())) {
                show(player, item, "64", "", null);
            }
        }, 2L);
    }

    private void show(Player player, ItemStack item, String amount, String price, @Nullable String error) {
        if (plugin.getServer().getPluginManager().isPluginEnabled("floodgate") && BedrockOrderForm.isBedrock(player)) {
            String name = PlainTextComponentSerializer.plainText().serialize(item.effectiveName());
            BedrockOrderForm.send(player, name, amount, price, error,
                    (a, p) -> plugin.getServer().getScheduler().runTask(plugin, () -> submit(player, item, a, p)),
                    () -> plugin.getServer().getScheduler().runTask(plugin, () -> cancel(player)));
            return;
        }
        List<DialogBody> body = new ArrayList<>();
        body.add(DialogBody.item(item).build());
        if (error != null) {
            body.add(DialogBody.plainMessage(MM.deserialize("<red>" + error)));
        }
        Dialog dialog = Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(MM.deserialize("<gold><b>New buy order"))
                        .body(body)
                        .inputs(List.of(
                                DialogInput.text("amount", MM.deserialize("Amount")).initial(amount).maxLength(7).build(),
                                DialogInput.text("price", MM.deserialize("Price per item ($)")).initial(price).maxLength(12).build()))
                        .build())
                .type(DialogType.confirmation(
                        button("<green><b>Create order", view -> submit(player, item, view.getText("amount"), view.getText("price"))),
                        button("<red>Cancel", view -> cancel(player)))));
        player.showDialog(dialog);
    }

    private ActionButton button(String label, Consumer<io.papermc.paper.dialog.DialogResponseView> onClick) {
        return ActionButton.builder(MM.deserialize(label))
                .action(DialogAction.customClick((view, audience) ->
                        plugin.getServer().getScheduler().runTask(plugin, () -> onClick.accept(view)), ONCE))
                .build();
    }

    private void cancel(Player player) {
        ChatInputHandler input = chatInput();
        if (input != null && input.hasPendingSession(player.getUniqueId())) {
            input.cancelSession(player);
        }
    }

    private void submit(Player player, ItemStack item, @Nullable String amountText, @Nullable String priceText) {
        String amount = amountText == null ? "" : amountText.trim();
        String price = priceText == null ? "" : priceText.trim().replace(",", "");
        String error = validate(amount, price);
        if (error != null) {
            show(player, item, amount, price, error);
            return;
        }
        ChatInputHandler input = chatInput();
        if (input == null || !input.hasPendingSession(player.getUniqueId())) {
            player.sendMessage(MM.deserialize("<red>That order timed out. Start again with <yellow>/order</yellow>."));
            return;
        }
        input.handleInput(player, amount);
        answerPrice(player, input, price, 10);
    }

    /** DonutOrders may open the price prompt a tick later, so wait for it briefly. */
    private void answerPrice(Player player, ChatInputHandler input, String price, int triesLeft) {
        if (input.hasPendingSession(player.getUniqueId())) {
            input.handleInput(player, price);
        } else if (triesLeft > 0) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> answerPrice(player, input, price, triesLeft - 1), 1L);
        }
    }

    /** Null when both are valid, else the message to show. */
    static @Nullable String validate(String amount, String price) {
        if (!amount.matches("\\d{1,7}") || Integer.parseInt(amount) <= 0) {
            return "Amount must be a whole number above 0.";
        }
        try {
            double value = Double.parseDouble(price);
            return value > 0 && Double.isFinite(value) ? null : "Price must be above 0.";
        } catch (NumberFormatException exception) {
            return "Price must be a number, like 12.5";
        }
    }

    /** DonutOrders keeps its handler in a private field with no getter (checked against 1.9.2). */
    private @Nullable ChatInputHandler chatInput() {
        Plugin donut = plugin.getServer().getPluginManager().getPlugin("DonutOrders");
        if (donut == null || !donut.isEnabled()) {
            return null;
        }
        try {
            Field field = DonutOrders.class.getDeclaredField("chatInputHandler");
            field.setAccessible(true);
            return (ChatInputHandler) field.get(donut);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            return null; // a DonutOrders update renamed it: players simply type in chat again
        }
    }
}
