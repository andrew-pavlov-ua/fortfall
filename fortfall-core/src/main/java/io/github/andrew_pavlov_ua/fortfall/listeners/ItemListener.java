package io.github.andrew_pavlov_ua.fortfall.listeners;

import io.github.andrew_pavlov_ua.fortfall.items.CustomItem;
import io.github.andrew_pavlov_ua.fortfall.items.Items;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Keyed;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Weapon abilities, armor set bonuses, rare drops, and guards that stop custom items being used up as vanilla items. */
public final class ItemListener implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final JavaPlugin plugin;
    private final Items items;
    private final Map<String, Long> cooldowns = new HashMap<>();
    private final Map<UUID, Integer> stormHits = new HashMap<>();

    public ItemListener(JavaPlugin plugin, Items items) {
        this.plugin = plugin;
        this.items = items;
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::applySetBonuses, 40L, 40L);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player) || !(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        CustomItem weapon = items.of(player.getInventory().getItemInMainHand());
        if (weapon == null) {
            return;
        }
        FileConfiguration config = plugin.getConfig();
        switch (weapon) {
            case BLOODFANG -> player.heal(event.getFinalDamage() * config.getDouble("weapons.bloodfang-lifesteal", 0.15));
            case STORMCALLER -> {
                int hits = stormHits.merge(player.getUniqueId(), 1, Integer::sum);
                if (hits >= config.getInt("weapons.stormcaller-every-hits", 3)
                        && ready(player, "storm", config.getInt("weapons.stormcaller-cooldown-seconds", 10))) {
                    stormHits.put(player.getUniqueId(), 0);
                    target.getWorld().strikeLightningEffect(target.getLocation());
                    event.setDamage(event.getDamage() + config.getDouble("weapons.stormcaller-bonus-damage", 4.0));
                }
            }
            case FROSTBITE -> target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                    config.getInt("weapons.frostbite-slowness-seconds", 3) * 20, 1));
            default -> {
            }
        }
    }

    @EventHandler
    public void onDash(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                || items.of(event.getItem()) != CustomItem.WINDBLADE) {
            return;
        }
        Player player = event.getPlayer();
        if (!ready(player, "dash", plugin.getConfig().getInt("weapons.windblade-cooldown-seconds", 8))) {
            player.sendActionBar(MM.deserialize("<gray>Windblade is recharging..."));
            return;
        }
        player.setVelocity(player.getLocation().getDirection().multiply(plugin.getConfig().getDouble("weapons.windblade-dash-power", 1.6)).setY(0.4));
        player.setFallDistance(0);
        player.getWorld().playSound(player, Sound.ENTITY_BREEZE_WIND_BURST, 1f, 1.2f);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (event.getEntity().getKiller() == null) {
            return;
        }
        ConfigurationSection drops = plugin.getConfig().getConfigurationSection("drops." + event.getEntityType().name());
        if (drops == null) {
            return;
        }
        for (String id : drops.getKeys(false)) {
            CustomItem type = CustomItem.fromId(id);
            if (type != null && ThreadLocalRandom.current().nextDouble() < drops.getDouble(id)) {
                event.getDrops().add(items.create(type, 1));
            }
        }
    }

    /** Unlocks every custom recipe in the vanilla recipe book. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.getPlayer().discoverRecipes(Arrays.stream(CustomItem.values()).map(type -> new NamespacedKey(plugin, type.id()))
                .filter(key -> plugin.getServer().getRecipe(key) != null).toList());
    }

    @EventHandler
    public void onCraft(PrepareItemCraftEvent event) {
        if (event.getRecipe() instanceof Keyed keyed && keyed.getKey().getNamespace().equals(plugin.getName().toLowerCase(java.util.Locale.ROOT))) {
            return; // our recipes (e.g. Star Shards) use custom items on purpose
        }
        for (ItemStack ingredient : event.getInventory().getMatrix()) {
            if (items.of(ingredient) != null) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent event) {
        if (items.of(event.getItem()) != null) {
            event.setCancelled(true); // a dispensed Breach Charge would become plain TNT
        }
    }

    private void applySetBonuses() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            ItemStack[] armor = player.getInventory().getArmorContents();
            if (fullSet(armor, "raider_")) {
                bonus(player, PotionEffectType.SPEED);
                bonus(player, PotionEffectType.HASTE);
            } else if (fullSet(armor, "guardian_")) {
                bonus(player, PotionEffectType.RESISTANCE);
            }
        }
    }

    private boolean fullSet(ItemStack[] armor, String prefix) {
        for (ItemStack piece : armor) {
            CustomItem type = items.of(piece);
            if (type == null || !type.id().startsWith(prefix)) {
                return false;
            }
        }
        return true;
    }

    private static void bonus(Player player, PotionEffectType type) {
        player.addPotionEffect(new PotionEffect(type, 60, 0, true, false, true));
    }

    private boolean ready(Player player, String ability, int seconds) {
        String key = player.getUniqueId() + ":" + ability;
        long now = System.currentTimeMillis();
        if (cooldowns.getOrDefault(key, 0L) > now) {
            return false;
        }
        cooldowns.put(key, now + seconds * 1000L);
        return true;
    }
}
