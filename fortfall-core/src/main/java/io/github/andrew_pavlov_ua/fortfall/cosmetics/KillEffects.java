package io.github.andrew_pavlov_ua.fortfall.cosmetics;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.menus.MainMenu;
import io.github.andrew_pavlov_ua.fortfall.menus.Menu;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.event.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Kill effects: cosmetics bought with in-game money, played where your victim dies. Pure looks, no power: a money
 * sink for rich players that keeps prices from inflating.
 */
public final class KillEffects implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    public enum Effect {
        BLOOD(Material.REDSTONE, "<red>Blood Burst", 5000),
        SOULS(Material.SOUL_LANTERN, "<aqua>Soul Flames", 15000),
        LIGHTNING(Material.LIGHTNING_ROD, "<yellow>Lightning Strike", 40000),
        FIREWORK(Material.FIREWORK_ROCKET, "<gold>Victory Firework", 75000),
        DRAGON(Material.DRAGON_HEAD, "<dark_purple>Dragon's Roar", 150000);

        final Material icon;
        final String name;
        final int price;

        Effect(Material icon, String name, int price) {
            this.icon = icon;
            this.name = name;
            this.price = price;
        }

        public Material icon() {
            return icon;
        }

        public String title() {
            return name;
        }
    }

    private final FortfallPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private final org.bukkit.NamespacedKey tokenKey;

    public KillEffects(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "cosmetics.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
        this.tokenKey = new org.bukkit.NamespacedKey(plugin, "kill_effect");
    }

    boolean owns(UUID player, Effect effect) {
        return data.getStringList(player + ".owned").contains(effect.name());
    }

    @Nullable Effect equipped(UUID player) {
        String name = data.getString(player + ".equipped");
        try {
            return name == null ? null : Effect.valueOf(name);
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }

    public void open(Player player) {
        UUID id = player.getUniqueId();
        Effect current = equipped(id);
        Menu menu = new Menu(27, MM.deserialize("<dark_gray>Kill effects"));
        for (int i = 0; i < Effect.values().length; i++) {
            Effect effect = Effect.values()[i];
            boolean owned = owns(id, effect);
            List<String> lore = new ArrayList<>(List.of("Plays where your victim falls.", "Looks only: no combat power.", ""));
            if (owned) {
                lore.add(effect == current ? "<green>✔ Equipped: click to take it off" : "<yellow>Click to equip");
                lore.add("<gray>Shift + right-click: turn it into an item");
                lore.add("<gray>to trade or sell on /ah");
            } else {
                lore.add("<red>✘ Not yours yet");
                lore.add("Buy it in /shop (VIP and up),");
                lore.add("or get one from a player (/ah).");
            }
            ItemStack icon = Menu.item(owned ? effect.icon : Material.GRAY_DYE, (owned ? "" : "<gray>") + "<b>" + effect.name, lore.toArray(String[]::new));
            icon.editMeta(meta -> meta.setEnchantmentGlintOverride(effect == current));
            menu.set(11 + i, icon, (p, click) -> click(p, effect, click));
        }
        menu.set(4, Menu.item(Material.PAPER, "<gold><b>Your kill effects", "Show off every kill.", "Keep them forever, switch any time,",
                "or trade them as items."), p -> {});
        menu.back(p -> MainMenu.open(plugin, p));
        player.openInventory(menu.getInventory());
    }

    private void click(Player player, Effect effect, org.bukkit.event.inventory.ClickType click) {
        UUID id = player.getUniqueId();
        if (!owns(id, effect)) {
            player.sendMessage(MM.deserialize("<gray>Buy " + effect.name + "<gray> in /shop (VIP and up), or get one from a player on /ah."));
            return;
        }
        if (click == org.bukkit.event.inventory.ClickType.SHIFT_RIGHT) {
            take(id, effect);
            player.getInventory().addItem(token(effect)).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
            player.sendMessage(MM.deserialize("<green>" + effect.name + "<green> is now an item: trade it or sell it on /ah. Right-click it to get it back."));
        } else {
            data.set(id + ".equipped", effect == equipped(id) ? null : effect.name());
        }
        save();
        open(player);
    }

    /** Adds an effect to the collection and equips it (shop purchase or a redeemed item). */
    public void unlock(Player player, Effect effect) {
        UUID id = player.getUniqueId();
        List<String> owned = new ArrayList<>(data.getStringList(id + ".owned"));
        owned.add(effect.name());
        data.set(id + ".owned", owned);
        data.set(id + ".equipped", effect.name());
        save();
        player.sendMessage(MM.deserialize("<green>✨ " + effect.name + "<green> is yours and equipped. See /killeffects."));
        preview(player, effect);
    }

    private void take(UUID id, Effect effect) {
        List<String> owned = new ArrayList<>(data.getStringList(id + ".owned"));
        owned.remove(effect.name());
        data.set(id + ".owned", owned);
        if (effect == equipped(id)) {
            data.set(id + ".equipped", null);
        }
    }

    /** The tradeable form: a glowing firework star that unlocks the effect when right-clicked. */
    public ItemStack token(Effect effect) {
        ItemStack item = Menu.item(Material.FIREWORK_STAR, "<light_purple><b>✨ Kill effect: </b>" + effect.name, "Right-click to add it to your", "kill effects (/killeffects).",
                "", "Tradeable: sell it on /ah.");
        item.editMeta(meta -> {
            meta.setEnchantmentGlintOverride(true);
            meta.getPersistentDataContainer().set(tokenKey, PersistentDataType.STRING, effect.name());
        });
        return item;
    }

    @EventHandler
    public void onRedeem(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        if (item == null || event.getHand() != EquipmentSlot.HAND || !event.getAction().isRightClick()) {
            return;
        }
        String name = item.getPersistentDataContainer().get(tokenKey, PersistentDataType.STRING);
        if (name == null) {
            return;
        }
        event.setCancelled(true);
        Effect effect;
        try {
            effect = Effect.valueOf(name);
        } catch (IllegalArgumentException unknown) {
            return;
        }
        Player player = event.getPlayer();
        if (owns(player.getUniqueId(), effect)) {
            player.sendMessage(MM.deserialize("<gray>You already have " + effect.name + "<gray>. Sell this one on /ah."));
            return;
        }
        item.subtract();
        unlock(player, effect);
    }

    /** /shop: ranked players buy straight into their collection; if they already own it, they get the tradeable item. */
    public void buy(Player player, Effect effect) {
        Economy economy = plugin.economy();
        if (!player.hasPermission("group.vip")) {
            player.sendMessage(MM.deserialize("<red>Kill effects in the shop are for VIP and up (/ranks). Others can buy them from players on /ah."));
            return;
        }
        if (economy == null || !economy.has(player, effect.price) || !economy.withdrawPlayer(player, effect.price).transactionSuccess()) {
            player.sendMessage(MM.deserialize("<red>You need " + (economy == null ? effect.price : economy.format(effect.price)) + " for that."));
            return;
        }
        if (owns(player.getUniqueId(), effect)) {
            player.getInventory().addItem(token(effect)).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
            player.sendMessage(MM.deserialize("<green>You already had it, so here it is as an item to trade or sell on /ah."));
        } else {
            unlock(player, effect);
        }
    }

    /** Shop icon for an effect. */
    public ItemStack shopIcon(Player viewer, Effect effect) {
        Economy economy = plugin.economy();
        boolean ranked = viewer.hasPermission("group.vip");
        return Menu.item(effect.icon, "<b>✨ " + effect.name, "Kill effect: plays where your victim falls.", "Looks only, no combat power.", "",
                "Price: <green>" + (economy == null ? effect.price : economy.format(effect.price)),
                owns(viewer.getUniqueId(), effect) ? "<gray>You own it: buying again gives a tradeable item" : "",
                ranked ? "<yellow>Click to buy" : "<red>VIP and up only <gray>(or buy from players on /ah)");
    }

    private void preview(Player player, Effect effect) {
        play(effect, player.getLocation().add(player.getLocation().getDirection().multiply(3)));
    }

    @EventHandler
    public void onKill(PlayerDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        Effect effect = killer == null || killer.equals(event.getEntity()) ? null : equipped(killer.getUniqueId());
        if (effect != null) {
            play(effect, event.getEntity().getLocation());
        }
    }

    static void play(Effect effect, Location at) {
        var world = at.getWorld();
        Location mid = at.clone().add(0, 1, 0);
        switch (effect) {
            case BLOOD -> {
                world.spawnParticle(Particle.BLOCK, mid, 60, 0.4, 0.6, 0.4, Material.REDSTONE_BLOCK.createBlockData());
                world.playSound(at, Sound.ENTITY_PLAYER_HURT_SWEET_BERRY_BUSH, 1f, 0.6f);
            }
            case SOULS -> {
                world.spawnParticle(Particle.SOUL_FIRE_FLAME, mid, 50, 0.3, 0.8, 0.3, 0.05);
                world.spawnParticle(Particle.SOUL, mid, 12, 0.4, 0.6, 0.4, 0.02);
                world.playSound(at, Sound.PARTICLE_SOUL_ESCAPE, 2f, 0.8f);
            }
            case LIGHTNING -> world.strikeLightningEffect(at);
            case FIREWORK -> { // particles, not a real firework: a detonating firework would hurt people nearby
                world.spawnParticle(Particle.FIREWORK, mid.clone().add(0, 1.5, 0), 120, 0.2, 0.2, 0.2, 0.35);
                world.spawnParticle(Particle.FLAME, mid.clone().add(0, 1.5, 0), 40, 0.6, 0.6, 0.6, 0.05);
                world.playSound(at, Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 2f, 1f);
                world.playSound(at, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 2f, 1f);
            }
            case DRAGON -> {
                world.spawnParticle(Particle.REVERSE_PORTAL, mid, 150, 0.5, 0.8, 0.5, 0.15);
                world.playSound(at, Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 1.2f);
            }
        }
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save cosmetics.yml: " + exception.getMessage());
        }
    }
}
