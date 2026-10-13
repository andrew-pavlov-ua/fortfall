package io.github.andrew_pavlov_ua.fortfall.items;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

/** Creates custom items and recognises them by a PDC tag, so renaming in an anvil keeps them working. */
public final class Items {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final NamespacedKey key;

    public Items(Plugin plugin) {
        this.key = new NamespacedKey(plugin, "item");
    }

    public ItemStack create(CustomItem type, int amount) {
        ItemStack stack = ItemStack.of(type.material(), amount);
        stack.editMeta(meta -> {
            meta.displayName(MM.deserialize("<!i>" + type.displayName()));
            meta.lore(type.lore().stream().map(line -> MM.deserialize("<!i><gray>" + line)).toList());
            meta.setEnchantmentGlintOverride(true);
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, type.id());
        });
        return stack;
    }

    public @Nullable CustomItem of(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        String id = stack.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return id == null ? null : CustomItem.fromId(id);
    }
}
