package io.github.andrew_pavlov_ua.fortfall.menus;

import org.bukkit.entity.Player;
import org.geysermc.cumulus.form.CustomForm;
import org.geysermc.floodgate.api.FloodgateApi;

import java.util.function.Consumer;

/** TextPrompt for Bedrock players. Separate class so Floodgate classes only load when Floodgate is installed. */
final class BedrockPrompt {

    private BedrockPrompt() {}

    static boolean isBedrock(Player player) {
        return FloodgateApi.getInstance().isFloodgatePlayer(player.getUniqueId());
    }

    /** onAnswer runs on a network thread; TextPrompt hops back to the main thread. */
    static void ask(Player player, String title, String hint, String label, String initial, Consumer<String> onAnswer) {
        CustomForm form = CustomForm.builder()
                .title(title)
                .label(hint)
                .input(label, "", initial)
                .validResultHandler(response -> onAnswer.accept(response.asInput(1)))
                .build();
        FloodgateApi.getInstance().sendForm(player.getUniqueId(), form);
    }
}
