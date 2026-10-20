package io.github.andrew_pavlov_ua.fortfall.orders;

import com.donutorders.DonutOrders;
import com.donutorders.gui.NewOrderGUI;
import com.donutorders.listener.ChatListener;
import com.donutorders.listener.PlayerQuitListener;
import com.donutorders.manager.ChatInputHandler;
import com.donutorders.manager.GUIManager;
import io.github.andrew_pavlov_ua.fortfall.menus.TextPrompt;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * DonutSMP-style buy orders: DonutOrders keeps the order book, payments and menus, but every question it would ask in
 * chat (search, amount, price) opens a window instead, and "New order" opens a Choose Item window with a search box
 * and one button per item. Works by standing in for DonutOrders' chat-input handler; typing in chat still answers.
 * Bedrock players get forms (TextPrompt) and keep DonutOrders' chest picker, as do players with fortfall.orders.classic.
 */
public final class OrderWindows extends ChatInputHandler implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(10)).build();

    private record Session(Consumer<String> onInput, Runnable onCancel) {}

    /** What's being ordered, for the price window. */
    private record Draft(@Nullable ItemStack item, int amount) {}

    private final JavaPlugin plugin;
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();
    private final Map<UUID, Draft> drafts = new ConcurrentHashMap<>();

    private OrderWindows(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** Puts this handler everywhere DonutOrders keeps its own (checked against 1.9.2). False if that failed. */
    public static boolean install(JavaPlugin plugin) {
        DonutOrders donut = DonutOrders.getInstance();
        if (donut == null || !donut.isEnabled()) {
            return false;
        }
        if (!donut.isPluginReady()) {
            // DonutOrders builds its handlers a few seconds after the world loads: try again until it's ready
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> install(plugin), 20L);
            return false;
        }
        OrderWindows windows = new OrderWindows(plugin);
        try {
            set(DonutOrders.class, donut, "chatInputHandler", windows);
            set(GUIManager.class, get(donut, "guiManager"), "chatInput", windows);
            for (var registered : HandlerList.getRegisteredListeners(donut)) {
                if (registered.getListener() instanceof ChatListener || registered.getListener() instanceof PlayerQuitListener) {
                    set(registered.getListener().getClass(), registered.getListener(), "chatInputHandler", windows);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            plugin.getLogger().warning("Order windows not installed (" + exception + "): DonutOrders keeps asking in chat.");
            return false;
        }
        plugin.getServer().getPluginManager().registerEvents(windows, plugin);
        allowEverything(plugin, donut);
        plugin.getLogger().info("Order windows installed: DonutOrders asks in windows, not chat.");
        return true;
    }

    /** Every survival item can be ordered: items.yml's list first (DonutOrders' picker order), then all the rest. */
    private static void allowEverything(JavaPlugin plugin, DonutOrders donut) {
        java.util.LinkedHashSet<Material> all = new java.util.LinkedHashSet<>(donut.getAllowedItemsManager().getAllowedMaterials());
        for (Material material : Material.values()) {
            if (!material.isLegacy() && material.isItem() && !material.isAir() && OrderText.orderable(material.name())) {
                all.add(material);
            }
        }
        try {
            set(donut.getAllowedItemsManager().getClass(), donut.getAllowedItemsManager(), "allowedMaterials", new ArrayList<>(all));
        } catch (ReflectiveOperationException | RuntimeException exception) {
            plugin.getLogger().warning("Couldn't allow every item in orders (" + exception + "): only items.yml's list.");
        }
    }

    // ---------------------------------------------------------------- DonutOrders' chat-input contract

    @Override
    public void requestInput(Player player, String prompt, Consumer<String> onInput, Runnable onCancel) {
        sessions.put(player.getUniqueId(), new Session(onInput, onCancel));
        plugin.getServer().getScheduler().runTask(plugin, () -> ask(player, prompt));
    }

    /** An answer from a window, or typed in chat (DonutOrders' chat listener calls this). */
    @Override
    public boolean handleInput(Player player, String text) {
        Session session = sessions.remove(player.getUniqueId());
        if (session == null) {
            return false;
        }
        String answer = text.trim();
        if (answer.equalsIgnoreCase("cancel")) {
            session.onCancel().run();
            return true;
        }
        Draft draft = drafts.get(player.getUniqueId());
        if (draft != null && draft.amount() == 0 && answer.matches("\\d{1,7}")) {
            drafts.put(player.getUniqueId(), new Draft(draft.item(), Integer.parseInt(answer))); // the price window shows it
        }
        session.onInput().accept(answer);
        return true;
    }

    @Override
    public void cancelSession(Player player) {
        Session session = sessions.remove(player.getUniqueId());
        drafts.remove(player.getUniqueId());
        if (session != null) {
            session.onCancel().run();
        }
    }

    @Override
    public boolean hasPendingSession(UUID player) {
        return sessions.containsKey(player);
    }

    @Override
    public void tickTimeouts() {
        // windows can't be lost in chat scroll: a session lasts until it's answered, cancelled or the player leaves
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
        drafts.remove(event.getPlayer().getUniqueId());
    }

    // ---------------------------------------------------------------- the windows

    private void ask(Player player, String prompt) {
        if (!player.isOnline() || !sessions.containsKey(player.getUniqueId())) {
            return;
        }
        String plain = OrderText.normalize(prompt);
        Kind kind = plain.contains("search") ? Kind.SEARCH : plain.contains("price") ? Kind.PRICE : plain.contains("amount") ? Kind.AMOUNT : Kind.OTHER;
        Draft draft = drafts.get(player.getUniqueId());
        if (kind == Kind.AMOUNT) {
            // a new amount question starts a new draft; the item is only known when it came from Choose Item just now
            draft = new Draft(draft != null && draft.amount() == 0 ? draft.item() : null, 0);
            drafts.put(player.getUniqueId(), draft);
        }
        Draft current = draft;
        if (plugin.getServer().getPluginManager().isPluginEnabled("floodgate") && BedrockCheck.isBedrock(player)) {
            TextPrompt.ask(plugin, player, kind.title, OrderText.readable(prompt), kind.label, "",
                    text -> handleInput(player, text), () -> cancelSession(player));
            return;
        }
        List<DialogBody> body = new ArrayList<>();
        if (kind == Kind.SEARCH) {
            body.add(DialogBody.item(ItemStack.of(Material.OAK_SIGN)).build());
        } else if (draft != null && draft.item() != null) {
            body.add(DialogBody.item(draft.item()).build());
        }
        if (kind == Kind.PRICE && draft != null && draft.amount() > 0) {
            body.add(DialogBody.plainMessage(MM.deserialize("<gray>Amount: <white>" + draft.amount())));
        }
        if (kind == Kind.OTHER || !plain.contains("enter")) {
            body.add(DialogBody.plainMessage(Component.text(OrderText.readable(prompt)))); // e.g. "Invalid price…" before asking again
        }
        ActionButton next = button(kind.button, view -> {
            String text = view.getText("value");
            if (kind == Kind.PRICE && current != null && current.amount() > 0) {
                review(player, current, text == null ? "" : text.trim(), prompt);
            } else {
                handleInput(player, text == null ? "" : text);
            }
        });
        player.showDialog(Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(MM.deserialize(kind.title)).canCloseWithEscape(false).body(body)
                        .inputs(List.of(DialogInput.text("value", MM.deserialize(kind.label)).initial(kind == Kind.AMOUNT ? "64" : "").maxLength(32).build()))
                        .build())
                .type(DialogType.confirmation(button("<red>Cancel", view -> cancelSession(player)), next))));
    }

    /** "Review Order": what the order will cost before DonutOrders creates it. */
    private void review(Player player, Draft draft, String priceText, String prompt) {
        double price;
        try {
            price = Double.parseDouble(priceText.replace(",", "").replace("$", ""));
        } catch (NumberFormatException exception) {
            price = Double.NaN;
        }
        if (!(price > 0) || Double.isInfinite(price)) {
            handleInput(player, priceText); // DonutOrders explains what's wrong and asks again
            return;
        }
        String total = String.format(Locale.ROOT, "%,.2f", price * draft.amount());
        List<ActionButton> buttons = new ArrayList<>();
        GUIManager gui = guiManager();
        if (draft.item() != null && gui != null) {
            // DonutOrders' price question already holds the amount, so a new amount restarts its flow for this item
            buttons.add(button("<yellow>Change amount", view -> {
                sessions.remove(player.getUniqueId());
                drafts.put(player.getUniqueId(), new Draft(draft.item(), 0));
                NewOrderGUI.beginAmountPriceFlow(gui, player, draft.item());
            }));
        }
        buttons.add(button("<yellow>Change price", view -> ask(player, prompt)));
        buttons.add(button("<green>Create order", view -> handleInput(player, priceText)));
        List<DialogBody> body = new ArrayList<>();
        if (draft.item() != null) {
            body.add(DialogBody.item(draft.item()).build());
        }
        body.add(DialogBody.plainMessage(MM.deserialize("<gray>Amount: <white>" + draft.amount())));
        body.add(DialogBody.plainMessage(MM.deserialize("<gray>Price per item: <green>$" + priceText)));
        body.add(DialogBody.plainMessage(MM.deserialize("<gray>You pay now: <green>$" + total + "</green> (refunded if not filled)")));
        player.showDialog(Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(MM.deserialize("Review order")).canCloseWithEscape(false).body(body).build())
                .type(DialogType.multiAction(buttons, button("<red>Cancel", view -> cancelSession(player)), 3))));
    }

    /** New order: a Choose Item window instead of DonutOrders' chest picker (Java players). */
    @EventHandler
    public void onOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player) || player.hasPermission("fortfall.orders.classic")
                || (plugin.getServer().getPluginManager().isPluginEnabled("floodgate") && BedrockCheck.isBedrock(player))) {
            return;
        }
        String title = PlainTextComponentSerializer.plainText().serialize(event.getView().title());
        if (!title.contains("ɴᴇᴡ ᴏʀᴅᴇʀ")) {
            return;
        }
        event.setCancelled(true);
        String query = title.contains("|") ? title.substring(title.indexOf('|') + 1).trim() : "";
        plugin.getServer().getScheduler().runTask(plugin, () -> chooseItem(player, query, 0));
    }

    /** Picked in DonutOrders' own chest picker (Bedrock, classic): remember the item so the review can change the amount. */
    @EventHandler
    public void onPick(org.bukkit.event.inventory.InventoryClickEvent event) {
        ItemStack clicked = event.getCurrentItem();
        if (event.getWhoClicked() instanceof Player player && clicked != null && !clicked.getType().isAir()
                && event.getClickedInventory() == event.getView().getTopInventory()
                && PlainTextComponentSerializer.plainText().serialize(event.getView().title()).contains("ɴᴇᴡ ᴏʀᴅᴇʀ")
                && clicked.getType() != Material.ENCHANTED_BOOK // books go on to pick an enchant: no plain book to restart with
                && DonutOrders.getInstance().getAllowedItemsManager().isAllowed(clicked.getType())) {
            drafts.put(player.getUniqueId(), new Draft(ItemStack.of(clicked.getType()), 0)); // a plain item, not the picker's icon with its lore
        }
    }

    private static final int PER_PAGE = 40;

    private void chooseItem(Player player, String query, int page) {
        GUIManager gui = guiManager();
        if (gui == null) {
            return;
        }
        List<Material> materials = NewOrderGUI.filterMaterials(DonutOrders.getInstance().getAllowedItemsManager().getAllowedMaterials(), query);
        List<ActionButton> buttons = new ArrayList<>();
        buttons.add(button("<white>Search", view -> chooseItem(player, view.getText("search") == null ? "" : view.getText("search").trim(), 0)));
        int pages = Math.max(1, (materials.size() + PER_PAGE - 1) / PER_PAGE);
        int shown = Math.clamp(page, 0, pages - 1);
        for (Material material : materials.subList(shown * PER_PAGE, Math.min(materials.size(), (shown + 1) * PER_PAGE))) {
            buttons.add(ActionButton.builder(Component.text().append(icon(material)).append(Component.text(" "))
                            .append(Component.translatable(material.translationKey())).build())
                    .width(150)
                    .action(DialogAction.customClick((view, audience) -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                        ItemStack item = ItemStack.of(material);
                        drafts.put(player.getUniqueId(), new Draft(item, 0));
                        NewOrderGUI.beginAmountPriceFlow(gui, player, item);
                    }), ONCE))
                    .build());
        }
        if (materials.isEmpty()) {
            buttons.add(button("<gray>Nothing matches \"" + MM.escapeTags(query) + "\"", view -> chooseItem(player, "", 0)));
        }
        if (shown > 0) {
            buttons.add(button("<yellow>← Previous page", view -> chooseItem(player, query, shown - 1)));
        }
        if (shown < pages - 1) {
            buttons.add(button("<yellow>Next page → <gray>(" + (shown + 2) + "/" + pages + ")", view -> chooseItem(player, query, shown + 1)));
        }
        player.showDialog(Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(MM.deserialize("Choose Item"))
                        .inputs(List.of(DialogInput.text("search", MM.deserialize("Search")).initial(query).maxLength(32).build()))
                        .build())
                .type(DialogType.multiAction(buttons, button("<red>Cancel", view -> gui.openPublicOrders(player, 0)), 4))));
    }

    // ---------------------------------------------------------------- helpers

    private enum Kind {
        SEARCH("Search Orders", "Search", "<green>Search"),
        AMOUNT("How many?", "Amount", "<green>Next"),
        PRICE("Price per item?", "Price", "<green>Review Order"),
        OTHER("Orders", "Answer", "<green>OK");

        final String title;
        final String label;
        final String button;

        Kind(String title, String label, String button) {
            this.title = title;
            this.label = label;
            this.button = button;
        }
    }

    private ActionButton button(String label, Consumer<DialogResponseView> onClick) {
        return ActionButton.builder(MM.deserialize(label))
                .action(DialogAction.customClick((view, audience) -> plugin.getServer().getScheduler().runTask(plugin, () -> onClick.accept(view)), ONCE))
                .build();
    }

    /** The item's own icon in the button: block textures for plain blocks, item sprites for the rest. */
    static Component icon(Material material) {
        String name = material.getKey().getKey();
        if (!material.isBlock() || name.endsWith("_door") || name.endsWith("_sign") || name.endsWith("_bed") || name.contains("candle")
                || name.endsWith("lantern") && !name.equals("sea_lantern") || name.endsWith("_banner") || name.endsWith("_head") || name.endsWith("_skull")
                || name.equals("hopper") || name.equals("cauldron") || name.equals("bell") || name.equals("campfire") || name.equals("brewing_stand")
                || name.equals("sugar_cane") || name.equals("kelp") || name.equals("chain") || name.endsWith("_chain")) {
            return Component.object(ObjectContents.sprite(Key.key("items"), Key.key("item/" + name)));
        }
        return Component.object(ObjectContents.sprite(Key.key("blocks"), Key.key("block/" + OrderText.blockTexture(name))));
    }

    private static @Nullable GUIManager guiManager() {
        try {
            return (GUIManager) get(DonutOrders.getInstance(), "guiManager");
        } catch (ReflectiveOperationException | RuntimeException exception) {
            return null;
        }
    }

    private static Object get(Object owner, String name) throws ReflectiveOperationException {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    /** Some of these are final in DonutOrders; Java still allows changing them (with a startup warning). */
    private static void set(Class<?> type, Object owner, String name, Object value) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(owner, value);
    }

    /** Floodgate check in its own class, so Floodgate classes only load when it's installed. */
    private static final class BedrockCheck {
        static boolean isBedrock(Player player) {
            return org.geysermc.floodgate.api.FloodgateApi.getInstance().isFloodgatePlayer(player.getUniqueId());
        }
    }
}
