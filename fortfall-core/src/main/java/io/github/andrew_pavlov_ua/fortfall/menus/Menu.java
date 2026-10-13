package io.github.andrew_pavlov_ua.fortfall.menus;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** A chest GUI whose slots run actions. Items can never be taken out. */
public final class Menu implements InventoryHolder {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final Inventory inventory;
    private final Map<Integer, BiConsumer<Player, ClickType>> actions = new HashMap<>();

    public Menu(int itemCount, Component title) {
        int rows = Math.clamp((itemCount + 8) / 9, 1, 6);
        this.inventory = Bukkit.createInventory(this, rows * 9, title);
    }

    public void set(int slot, ItemStack icon, Consumer<Player> action) {
        set(slot, icon, (player, click) -> action.accept(player));
    }

    /** For buttons that do different things on left and right click. */
    public void set(int slot, ItemStack icon, BiConsumer<Player, ClickType> action) {
        inventory.setItem(slot, icon);
        actions.put(slot, action);
    }

    /** The one Back button style, always in the bottom-left corner. */
    public void back(Consumer<Player> action) {
        set(inventory.getSize() - 9, item(Material.ARROW, "<yellow><b>« Back"), action);
    }

    /** A named icon with gray lore lines (MiniMessage). */
    public static ItemStack item(Material material, String name, String... lore) {
        ItemStack stack = ItemStack.of(material);
        stack.editMeta(meta -> {
            meta.displayName(MM.deserialize("<!i>" + name));
            meta.lore(Arrays.stream(lore).map(line -> MM.deserialize("<!i><gray>" + line)).toList());
        });
        return stack;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    public static final class ClickListener implements Listener {
        @EventHandler
        public void onClick(InventoryClickEvent event) {
            if (!(event.getView().getTopInventory().getHolder(false) instanceof Menu menu)) {
                return;
            }
            event.setCancelled(true);
            if (event.getClickedInventory() == menu.inventory && event.getWhoClicked() instanceof Player player) {
                BiConsumer<Player, ClickType> action = menu.actions.get(event.getSlot());
                if (action != null) {
                    action.accept(player, event.getClick());
                }
            }
        }

        @EventHandler
        public void onDrag(InventoryDragEvent event) {
            if (event.getView().getTopInventory().getHolder(false) instanceof Menu) {
                event.setCancelled(true);
            }
        }
    }
}
