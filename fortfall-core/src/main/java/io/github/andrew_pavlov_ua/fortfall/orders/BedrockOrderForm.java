package io.github.andrew_pavlov_ua.fortfall.orders;

import org.bukkit.entity.Player;
import org.geysermc.cumulus.form.CustomForm;
import org.geysermc.floodgate.api.FloodgateApi;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;

/** The order dialog as a native Bedrock form (Floodgate), since Geyser doesn't show Java dialogs. Only loaded when Floodgate is. */
final class BedrockOrderForm {

    private BedrockOrderForm() {}

    static boolean isBedrock(Player player) {
        return FloodgateApi.getInstance().isFloodgatePlayer(player.getUniqueId());
    }

    /** Answers arrive on a network thread; callers hop back to the main thread. */
    static void send(Player player, String itemName, String amount, String price, @Nullable String error,
                     BiConsumer<String, String> onSubmit, Runnable onCancel) {
        CustomForm form = CustomForm.builder()
                .title("New buy order")
                .label("Item: " + itemName + (error == null ? "" : "\n§c" + error))
                .input("Amount", "64", amount)
                .input("Price per item ($)", "e.g. 12.5", price)
                .validResultHandler(response -> onSubmit.accept(response.asInput(1), response.asInput(2)))
                .closedOrInvalidResultHandler(onCancel)
                .build();
        FloodgateApi.getInstance().sendForm(player.getUniqueId(), form);
    }
}
