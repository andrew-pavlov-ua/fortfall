package io.github.andrew_pavlov_ua.fortfall.heart;

import github.nighter.smartspawner.api.SmartSpawnerAPI;
import github.nighter.smartspawner.api.SmartSpawnerProvider;
import github.nighter.smartspawner.api.data.SpawnerDataDTO;
import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import io.github.andrew_pavlov_ua.fortfall.heart.HeartStore.Heart;
import io.github.andrew_pavlov_ua.fortfall.items.CustomItem;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Star Shard Spawner: 16 Star Shards (2 in each slot) around a Blaze spawner. It is SmartSpawner's own nether-star item
 * spawner (configured in SmartSpawner's spawner_items.yml to drop what a Blaze spawner drops, named "Star Shard Spawner"),
 * so placing, stacking (only with Star Shard Spawners), breaking, hoppers and its menu all work exactly like any spawner.
 * Each cycle it runs, every stacked Star Shard Spawner has a small chance to find a Star Shard for the Fortress Heart of
 * the claim it stands in. Separate class so it only loads when SmartSpawner is installed.
 */
public final class StarSpawners implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    static final Material TYPE = Material.NETHER_STAR; // the item-spawner kind that is the Star Shard Spawner
    static final EntityType BASE = EntityType.BLAZE;   // the spawner it is crafted from
    static final int SHARDS_PER_SLOT = 2;

    private final FortfallPlugin plugin;
    private final NamespacedKey recipeKey;

    public StarSpawners(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.recipeKey = new NamespacedKey(plugin, CustomItem.STAR_SPAWNER.id());
        ShapedRecipe recipe = new ShapedRecipe(recipeKey, plugin.items().create(CustomItem.STAR_SPAWNER, 1));
        recipe.shape("SSS", "SBS", "SSS");
        recipe.setIngredient('S', RecipeChoice.exactChoice(plugin.items().create(CustomItem.STAR_SHARD, 1)));
        recipe.setIngredient('B', Material.SPAWNER);
        plugin.getServer().addRecipe(recipe);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::cycle, 500L, 500L);
    }

    /** The SmartSpawner item underneath a Star Shard Spawner item. */
    public static ItemStack base(int amount) {
        return SmartSpawnerProvider.getAPI().createItemSpawnerItem(TYPE, amount);
    }

    static boolean isStarSpawner(SpawnerDataDTO spawner) {
        return spawner.isItemSpawner() && spawner.getSpawnedItemMaterial() == TYPE;
    }

    // ---------------------------------------------------------------- crafting: 2 shards per slot

    @EventHandler
    public void onPrepare(PrepareItemCraftEvent event) {
        if (!(event.getRecipe() instanceof ShapedRecipe recipe) || !recipe.getKey().equals(recipeKey)) {
            return;
        }
        ItemStack[] matrix = event.getInventory().getMatrix();
        SmartSpawnerAPI api = SmartSpawnerProvider.getAPI();
        ItemStack middle = matrix[4];
        boolean blaze = middle != null && api.isSmartSpawner(middle) && !api.isItemSpawner(middle) && api.getSpawnerEntityType(middle) == BASE;
        if (!blaze || crafts(matrix, false) == 0) {
            event.getInventory().setResult(null);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (!(event.getRecipe() instanceof ShapedRecipe recipe) || !recipe.getKey().equals(recipeKey)) {
            return;
        }
        // Done by hand: vanilla would take 1 shard per slot, and shift-click must craft as many as the grid allows.
        event.setCancelled(true);
        ItemStack[] matrix = event.getInventory().getMatrix();
        int crafts = crafts(matrix, event.isShiftClick());
        if (crafts == 0) {
            return;
        }
        for (int i = 0; i < matrix.length; i++) {
            matrix[i].subtract(i == 4 ? crafts : crafts * SHARDS_PER_SLOT);
        }
        event.getInventory().setMatrix(matrix);
        Player player = (Player) event.getWhoClicked();
        player.getInventory().addItem(plugin.items().create(CustomItem.STAR_SPAWNER, crafts))
                .values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        player.playSound(player, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 1.2f);
        player.sendMessage(MM.deserialize("<light_purple>Crafted " + crafts + " Star Shard Spawner" + (crafts == 1 ? "" : "s")
                + ".</light_purple> <gray>Place it in your claim: the shards it finds go into your Fortress Heart."));
    }

    /** One craft, or with shift as many as the spawners in the middle and the shards (2 per slot each) allow. */
    static int crafts(ItemStack[] matrix, boolean all) {
        int most = matrix[4] == null ? 0 : matrix[4].getAmount();
        for (int i = 0; i < matrix.length; i++) {
            if (i != 4) {
                most = Math.min(most, matrix[i] == null ? 0 : matrix[i].getAmount() / SHARDS_PER_SLOT);
            }
        }
        return all ? most : Math.min(1, most);
    }

    /** Star Shard Spawners crafted before they were SmartSpawner's own type were Blaze spawners: swap them on join. */
    @EventHandler
    public void onJoin(org.bukkit.event.player.PlayerJoinEvent event) {
        SmartSpawnerAPI api = SmartSpawnerProvider.getAPI();
        var inventory = event.getPlayer().getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (plugin.items().of(stack) == CustomItem.STAR_SPAWNER && !api.isItemSpawner(stack)) {
                inventory.setItem(slot, plugin.items().create(CustomItem.STAR_SPAWNER, stack.getAmount()));
            }
        }
    }

    // ---------------------------------------------------------------- finding shards

    private void cycle() {
        double chance = plugin.getConfig().getDouble("star-spawner.chance-per-spawner", 0.001);
        int range = plugin.getConfig().getInt("star-spawner.player-range", 64);
        for (SpawnerDataDTO spawner : SmartSpawnerProvider.getAPI().getAllSpawners()) {
            Location at = spawner.getLocation();
            if (!isStarSpawner(spawner) || at.getWorld() == null || !at.isChunkLoaded() || at.getNearbyPlayers(range).isEmpty()) {
                continue;
            }
            if (!found(spawner.getStackSize(), chance, ThreadLocalRandom.current().nextDouble())) {
                continue;
            }
            Heart heart = heartAt(at);
            if (heart == null) {
                continue; // the Heart of the claim it stands in keeps the shards; none, none found
            }
            heart.starShards++;
            plugin.hearts().markDirty();
            plugin.getLogger().info("Star Shard Spawner x" + spawner.getStackSize() + " at " + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ()
                    + " found a Star Shard for " + plugin.getServer().getOfflinePlayer(heart.owner).getName() + " (" + heart.starShards + " stored)");
            Player online = plugin.getServer().getPlayer(heart.owner);
            if (online != null) {
                online.sendMessage(MM.deserialize("<light_purple>✦ Your Star Shard Spawner found a Star Shard!</light_purple> <gray>It's in your Fortress Heart ("
                        + heart.starShards + " stored)."));
                online.playSound(online, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.4f);
            }
        }
    }

    private @Nullable Heart heartAt(Location at) {
        return plugin.hearts().heartAt(at);
    }

    /** Each stacked spawner rolls once per cycle; with small chances that's simply stack x chance. */
    static boolean found(int stackSize, double chancePerSpawner, double roll) {
        return roll < Math.min(1, stackSize * chancePerSpawner);
    }
}
