package io.github.andrew_pavlov_ua.fortfall.listeners;

import io.github.andrew_pavlov_ua.fortfall.items.CustomItem;
import io.github.andrew_pavlov_ua.fortfall.items.Items;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Stellar Pickaxe (3x3 mining, smelted ore drops) and Astral Blade (marks targets for extra damage). */
public final class StarTools implements Listener {
    private static final long MARK_MILLIS = 5000;
    private static final double MARK_BONUS = 1.10;

    private final Items items;
    private final Map<Material, Material> smelted = new EnumMap<>(Material.class);
    private final Map<UUID, Long> markedUntil = new HashMap<>();
    private boolean breakingExtra; // guards the extra 3x3 breaks from triggering 3x3 again

    public StarTools(JavaPlugin plugin, Items items) {
        this.items = items;
        for (Iterator<Recipe> it = plugin.getServer().recipeIterator(); it.hasNext(); ) {
            if (it.next() instanceof FurnaceRecipe furnace) {
                smelted.putIfAbsent(furnace.getInput().getType(), furnace.getResult().getType());
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (breakingExtra || player.isSneaking() || items.of(player.getInventory().getItemInMainHand()) != CustomItem.STELLAR_PICKAXE) {
            return;
        }
        Block center = event.getBlock();
        float hardness = center.getType().getHardness();
        breakingExtra = true;
        try {
            for (Block block : plane(center, player.getLocation().getPitch(), player.getFacing())) {
                Material type = block.getType();
                // Only blocks about as hard as the one mined; no containers/spawners. breakBlock fires a normal
                // BlockBreakEvent, so claims, Reinforced Obsidian and SmartSpawner rules still apply.
                if (!type.isAir() && type.getHardness() >= 0 && type.getHardness() <= hardness + 1.5f
                        && !(block.getState(false) instanceof org.bukkit.block.TileState)) {
                    player.breakBlock(block);
                }
            }
        } finally {
            breakingExtra = false;
        }
    }

    /** The 8 blocks around center in the plane facing the player. */
    static List<Block> plane(Block center, float pitch, BlockFace facing) {
        List<Block> blocks = new ArrayList<>(8);
        boolean flat = Math.abs(pitch) > 50; // looking up or down: mine a horizontal layer
        boolean alongX = facing == BlockFace.NORTH || facing == BlockFace.SOUTH;
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                if (a == 0 && b == 0) {
                    continue;
                }
                blocks.add(flat ? center.getRelative(a, 0, b) : alongX ? center.getRelative(a, b, 0) : center.getRelative(0, b, a));
            }
        }
        return blocks;
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrops(BlockDropItemEvent event) {
        String broken = event.getBlockState().getType().name();
        if (!(broken.endsWith("_ORE") || broken.equals("ANCIENT_DEBRIS"))
                || items.of(event.getPlayer().getInventory().getItemInMainHand()) != CustomItem.STELLAR_PICKAXE) {
            return;
        }
        for (Item drop : event.getItems()) {
            ItemStack stack = drop.getItemStack();
            Material result = smelted.get(stack.getType());
            if (result != null) {
                drop.setItemStack(ItemStack.of(result, stack.getAmount()));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        if (markedUntil.getOrDefault(target.getUniqueId(), 0L) > System.currentTimeMillis()) {
            event.setDamage(event.getDamage() * MARK_BONUS);
        }
        Player attacker = event.getDamager() instanceof Player p ? p
                : event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player p ? p : null;
        if (attacker != null && event.getDamager() == attacker
                && items.of(attacker.getInventory().getItemInMainHand()) == CustomItem.ASTRAL_BLADE) {
            markedUntil.put(target.getUniqueId(), System.currentTimeMillis() + MARK_MILLIS);
            target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, (int) (MARK_MILLIS / 50), 0, true, false));
            markedUntil.values().removeIf(until -> until < System.currentTimeMillis());
        }
    }
}
