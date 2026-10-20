package io.github.andrew_pavlov_ua.fortfall.market;

import io.github.andrew_pavlov_ua.fortfall.menus.TextPrompt;
import me.elaineqheart.auctionHouse.AuctionHouse;
import me.elaineqheart.auctionHouse.GUI.other.input.InputGUIManager;
import me.elaineqheart.auctionHouse.GUI.other.input.InputHandler;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Field;

/**
 * AuctionHouse asks for text (search, prices, amounts) in an anvil or in chat. This takes over its input manager, so
 * every one of those asks with a pop-up window instead (a dialog on Java, a form on Bedrock), DonutSMP style.
 */
public final class AhInput extends InputGUIManager {
    private final JavaPlugin plugin;

    private AhInput(JavaPlugin plugin) {
        super(AuctionHouse.getInstance());
        this.plugin = plugin;
    }

    @Override
    public void open(Player player, String title, InputHandler handler) {
        // AuctionHouse passes its messages.yml key (e.g. inventory-titles.anvil-search) and translates it later itself
        String raw = title.startsWith("inventory-titles.") ? messages().getString(title, "") : title;
        String plain = PlainTextComponentSerializer.plainText().serialize(LegacyComponentSerializer.legacyAmpersand()
                .deserialize(raw.replace('§', '&')));
        String label = title.contains("search") ? "Item name" : title.contains("amount") ? "Amount" : title.contains("bid") ? "Bid" : "Reason";
        TextPrompt.ask(plugin, player, plain.isBlank() ? "Auction House" : plain, "Type it below, then press OK.", label, "",
                text -> handler.execute(player, text), () -> handler.onClose(player));
    }

    private static org.bukkit.configuration.file.YamlConfiguration messages() {
        return org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File(AuctionHouse.getInstance().getDataFolder(), "messages.yml"));
    }

    /** AuctionHouse keeps its manager in a private static field with only a getter (checked against 1.5.6). */
    public static void install(JavaPlugin plugin) {
        try {
            Field field = AuctionHouse.class.getDeclaredField("inputGUIManager");
            field.setAccessible(true);
            field.set(null, new AhInput(plugin));
        } catch (ReflectiveOperationException | RuntimeException exception) {
            plugin.getLogger().warning("AuctionHouse input windows not installed (" + exception + "): it keeps its anvil/chat input.");
        }
    }
}
