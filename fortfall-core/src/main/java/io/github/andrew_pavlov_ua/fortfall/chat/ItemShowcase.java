package io.github.andrew_pavlov_ua.fortfall.chat;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;

import java.util.regex.Pattern;

/** "[item]" (or "[i]") in a chat message becomes the held item's name; hovering it shows the full tooltip. */
public final class ItemShowcase implements Listener {
    private static final Pattern TAG = Pattern.compile("\\[(?i:item|i)]");

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        ItemStack hand = event.getPlayer().getInventory().getItemInMainHand().clone();
        Component shown = hand.isEmpty() ? Component.text("[nothing]", NamedTextColor.GRAY)
                : Component.text("[", NamedTextColor.AQUA).append(hand.effectiveName())
                        .append(Component.text((hand.getAmount() > 1 ? " x" + hand.getAmount() : "") + "]", NamedTextColor.AQUA))
                        .hoverEvent(hand.asHoverEvent());
        event.message(event.message().replaceText(b -> b.match(TAG).replacement(shown).times(3)));
    }
}
