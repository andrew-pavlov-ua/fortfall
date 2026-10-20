package io.github.andrew_pavlov_ua.fortfall.items;

import io.github.andrew_pavlov_ua.fortfall.heart.FortressHearts;
import io.github.andrew_pavlov_ua.fortfall.heart.StarSpawners;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

/** Creates custom items and recognises them by a PDC tag, so renaming in an anvil keeps them working. */
public final class Items {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final NamespacedKey key;
    private final NamespacedKey tierKey;

    public Items(Plugin plugin) {
        this.key = new NamespacedKey(plugin, "item");
        this.tierKey = new NamespacedKey(plugin, "tier");
    }

    public ItemStack create(CustomItem type, int amount) {
        return create(type, amount, 1);
    }

    /** Tier I carries no tier tag, so it stays identical to (and stacks with) items made before tiers existed. */
    public ItemStack create(CustomItem type, int amount, int tier) {
        ItemStack stack = type == CustomItem.STAR_SPAWNER && Bukkit.getPluginManager().isPluginEnabled("SmartSpawner")
                ? StarSpawners.base(amount) // a real SmartSpawner item underneath
                : ItemStack.of(type.material(), amount);
        stack.editMeta(meta -> {
            meta.displayName(MM.deserialize("<!i>" + type.displayName() + (tier > 1 ? " " + FortressHearts.roman(tier) : "")));
            meta.lore(type.lore().stream().map(line -> MM.deserialize("<!i><gray>" + line)).toList());
            meta.setEnchantmentGlintOverride(true);
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, type.id());
            if (tier > 1) {
                meta.getPersistentDataContainer().set(tierKey, PersistentDataType.INTEGER, tier);
            }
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

    public int tier(@Nullable ItemStack stack) {
        return stack == null || stack.isEmpty() ? 1 : stack.getPersistentDataContainer().getOrDefault(tierKey, PersistentDataType.INTEGER, 1);
    }
}
