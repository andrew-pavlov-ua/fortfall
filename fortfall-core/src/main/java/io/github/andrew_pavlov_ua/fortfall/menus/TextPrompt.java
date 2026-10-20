package io.github.andrew_pavlov_ua.fortfall.menus;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

/** Asks a player for one line of text: a dialog on Java, a Floodgate form on Bedrock. Answers arrive on the main thread. */
public final class TextPrompt {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build();

    private TextPrompt() {}

    public static void ask(Plugin plugin, Player player, String title, String hint, String label, String initial, Consumer<String> onAnswer) {
        ask(plugin, player, title, hint, label, initial, onAnswer, () -> {});
    }

    /** onCancel runs on Cancel or an empty answer (closing the window with Esc runs neither). */
    public static void ask(Plugin plugin, Player player, String title, String hint, String label, String initial,
                           Consumer<String> onAnswer, Runnable onCancel) {
        player.closeInventory();
        Consumer<String> answer = text -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            String trimmed = text == null ? "" : text.trim();
            if (!player.isOnline()) {
                return;
            }
            if (trimmed.isEmpty()) {
                onCancel.run();
            } else {
                onAnswer.accept(trimmed);
            }
        });
        if (plugin.getServer().getPluginManager().isPluginEnabled("floodgate") && BedrockPrompt.isBedrock(player)) {
            BedrockPrompt.ask(player, title, hint, label, initial, answer);
            return;
        }
        Dialog dialog = Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(MM.deserialize("<gold><b>" + title))
                        .body(List.of(DialogBody.plainMessage(MM.deserialize("<gray>" + hint))))
                        .inputs(List.of(DialogInput.text("value", MM.deserialize(label)).initial(initial).maxLength(32).build()))
                        .build())
                .type(DialogType.confirmation(
                        ActionButton.builder(MM.deserialize("<green><b>OK"))
                                .action(DialogAction.customClick((view, audience) -> answer.accept(view.getText("value")), ONCE)).build(),
                        ActionButton.builder(MM.deserialize("<red>Cancel"))
                                .action(DialogAction.customClick((view, audience) -> answer.accept(""), ONCE)).build())));
        player.showDialog(dialog);
    }
}
