package io.github.andrew_pavlov_ua.fortfall.menus;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * The menu star: everyone carries one in the last hotbar slot, selected when they join or respawn; right-click opens
 * /menu. Can't be dropped, never lost on death. It only opens a menu, so a copy somewhere else is harmless.
 */
public final class MenuItem implements Listener {
    private static final int SLOT = 8; // last hotbar slot

    private final FortfallPlugin plugin;
    private final NamespacedKey key;

    public MenuItem(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "menu_item");
    }

    ItemStack create() {
        ItemStack star = Menu.item(Material.NETHER_STAR, "<gradient:#ff3b1f:#ffb000><b>⚔ FORTFALL Menu</b></gradient> <gray>(right-click)",
                "Shop, homes, claims, cases, ranks,", "your Heart, clans and everything else.", "", "<yellow>Right-click to open");
        star.editMeta(meta -> meta.getPersistentDataContainer().set(key, PersistentDataType.BOOLEAN, true));
        return star;
    }

    boolean is(ItemStack item) {
        return item != null && !item.isEmpty() && item.getPersistentDataContainer().has(key);
    }

    /**
     * Puts the star in the last hotbar slot and selects it, so it's in hand right after spawning. Whatever was in
     * that slot moves to a free slot (a starter-kit item, say); a star found elsewhere is moved back.
     */
    void give(Player player) {
        var inventory = player.getInventory();
        ItemStack star = null;
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (is(inventory.getItem(slot))) {
                star = inventory.getItem(slot);
                inventory.setItem(slot, null);
                break;
            }
        }
        ItemStack displaced = inventory.getItem(SLOT);
        inventory.setItem(SLOT, star == null ? create() : star);
        if (displaced != null && !displaced.isEmpty() && !is(displaced)) {
            inventory.addItem(displaced).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        }
        inventory.setHeldItemSlot(SLOT);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        // After the AuthMe login: AuthMe hides the inventory until then and restores it afterwards, which would wipe a
        // star given at join. Checks once a second for up to 2 minutes (Essentials' starter kit has landed by then).
        Player player = event.getPlayer();
        int[] tries = {0};
        plugin.getServer().getScheduler().runTaskTimer(plugin, task -> {
            if (!player.isOnline() || ++tries[0] > 120) {
                task.cancel();
            } else if (plugin.isAuthenticated(player)) {
                task.cancel();
                give(player);
            }
        }, 20L, 20L);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        plugin.getServer().getScheduler().runTask(plugin, () -> give(event.getPlayer()));
    }

    /** Right-click in the air or on plain blocks; doors, chests, kiosks and case vaults keep working with the star in hand. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        var block = event.getClickedBlock();
        if (block != null && event.useInteractedBlock() == org.bukkit.event.Event.Result.DENY) {
            return; // a kiosk, vault or claim already handled this block click (air clicks always come "denied")
        }
        if (block != null && block.getType().isInteractable() && !event.getPlayer().isSneaking()) {
            return;
        }
        if (event.getHand() == EquipmentSlot.HAND && event.getAction().isRightClick() && is(event.getItem())) {
            event.setCancelled(true);
            MainMenu.open(plugin, event.getPlayer());
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (is(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    /** Never dropped on death (raiders can't loot it); a new one comes on respawn. */
    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        event.getDrops().removeIf(this::is);
    }
}
