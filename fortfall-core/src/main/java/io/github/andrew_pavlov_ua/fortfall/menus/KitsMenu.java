package io.github.andrew_pavlov_ua.fortfall.menus;

import com.earth2me.essentials.Essentials;
import com.earth2me.essentials.Kit;
import com.earth2me.essentials.User;
import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.heart.FortressHearts;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static io.github.andrew_pavlov_ua.fortfall.menus.Menu.item;

/** /kits and /menu → Kits: every Essentials kit, what's in it, and whether you can claim it now. Click to claim. */
public final class KitsMenu {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final List<String> ORDER = List.of("starter", "vip", "vipplus", "elite", "legend", "titan", "overlord", "emperor");
    private static final Map<String, Material> ICONS = Map.of("starter", Material.STONE_SWORD, "vip", Material.IRON_CHESTPLATE,
            "vipplus", Material.DIAMOND_SWORD, "elite", Material.DIAMOND_CHESTPLATE, "legend", Material.ENDER_PEARL, "titan", Material.NETHERITE_INGOT,
            "overlord", Material.TRIAL_KEY, "emperor", Material.DRAGON_HEAD);
    private static final Map<String, String> RANKS = Map.of("vip", "VIP", "vipplus", "VIP+", "elite", "Elite", "legend", "Legend", "titan", "Titan",
            "overlord", "Overlord", "emperor", "Emperor");

    private KitsMenu() {}

    public static void open(FortfallPlugin plugin, Player player) {
        if (!(Bukkit.getPluginManager().getPlugin("Essentials") instanceof Essentials essentials)) {
            return;
        }
        User user = essentials.getUser(player);
        List<String> names = new ArrayList<>(ORDER.stream().filter(essentials.getKits().getKitKeys()::contains).toList());
        essentials.getKits().getKitKeys().stream().filter(k -> !names.contains(k)).sorted().forEach(names::add);
        Menu menu = new Menu(names.size() + 18, MM.deserialize("<dark_gray>Kits"));
        for (int i = 0; i < names.size() && i < 36; i++) {
            String name = names.get(i);
            List<String> lore = new ArrayList<>();
            String status;
            boolean ready = false;
            try {
                Kit kit = new Kit(name, essentials);
                kit.getItems(user).stream().limit(8).forEach(line -> lore.add("<white>" + KitLines.pretty(line)));
                long next = kit.getNextUse(user);
                if (!player.hasPermission("essentials.kits." + name)) {
                    status = "<red>Needs " + RANKS.getOrDefault(name, name) + " or higher: /ranks";
                } else if (next == 0) {
                    status = "<green><b>Ready! Click to claim";
                    ready = true;
                } else if (next < 0) {
                    status = "<gray>Already claimed (one time only)";
                } else {
                    status = "<yellow>Ready in " + FortressHearts.duration(next - System.currentTimeMillis());
                }
            } catch (Exception exception) {
                status = "<red>Unavailable";
            }
            lore.add("");
            lore.add(status);
            ItemStack icon = item(ICONS.getOrDefault(name, Material.CHEST), "<gold><b>" + RANKS.getOrDefault(name, KitLines.capital(name)) + " kit",
                    lore.toArray(String[]::new));
            boolean claimable = ready;
            icon.editMeta(meta -> meta.setEnchantmentGlintOverride(claimable));
            menu.set(i, icon, p -> {
                p.closeInventory();
                p.chat("/kit " + name); // Essentials gives it and explains any refusal
            });
        }
        menu.back(p -> MainMenu.open(plugin, p));
        player.openInventory(menu.getInventory());
    }
}
