package io.github.andrew_pavlov_ua.fortfall.raid;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.ClaimPermission;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import me.ryanhamshire.GriefPrevention.events.ClaimPermissionCheckEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.plugin.Plugin;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.logging.Level;

/**
 * Spawners are raid loot: anyone may mine them inside other players' claims (never in admin claims). Opening, selling
 * from and stacking someone else's spawner stay protected. The claim owner is warned when it happens.
 */
public final class SpawnerRaids implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final FortfallPlugin plugin;

    public SpawnerRaids(FortfallPlugin plugin) {
        this.plugin = plugin;
        // SmartSpawner registers its protection hooks while enabling; wrap them once the server has started.
        plugin.getServer().getScheduler().runTask(plugin, this::wrapSmartSpawnerHook);
    }

    /** GriefPrevention: allow breaking (only breaking) a spawner in a player claim. */
    @EventHandler
    public void onClaimCheck(ClaimPermissionCheckEvent event) {
        if (event.getRequiredPermission() == ClaimPermission.Build && event.getTriggeringEvent() instanceof BlockBreakEvent breakEvent
                && breakEvent.getBlock().getType() == Material.SPAWNER && !event.getClaim().isAdminClaim()
                && plugin.isAuthenticated(breakEvent.getPlayer())) {
            event.setDenialReason(null);
        }
    }

    /** SmartSpawner cancels the event and removes the block itself, so check a tick later whether it really went. */
    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        Claim claim = raidableClaim(block.getLocation());
        Player breaker = event.getPlayer();
        if (block.getType() != Material.SPAWNER || claim == null || breaker.getUniqueId().equals(claim.getOwnerID())) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            Player owner = claim.getOwnerID() == null ? null : plugin.getServer().getPlayer(claim.getOwnerID());
            if (block.getType() != Material.SPAWNER) {
                plugin.titles().award(breaker.getUniqueId(), io.github.andrew_pavlov_ua.fortfall.titles.Titles.Kind.YOINKER);
            }
            if (block.getType() != Material.SPAWNER && owner == null) {
                plugin.raidReport().note(claim.getOwnerID(), "<gold>⛏</gold> <yellow>" + breaker.getName()
                        + "</yellow> <gray>stole a spawner from your claim at " + block.getX() + " " + block.getY() + " " + block.getZ() + ".");
            }
            if (block.getType() != Material.SPAWNER && owner != null) {
                owner.sendMessage(MM.deserialize("<red><b>⚠ RAID</b> <gray>" + breaker.getName() + " mined a spawner in your claim at <white>"
                        + block.getX() + " " + block.getY() + " " + block.getZ()));
            }
        });
    }

    private static Claim raidableClaim(Location location) {
        Claim claim = GriefPrevention.instance.dataStore.getClaimAt(location, true, null);
        return claim == null || claim.isAdminClaim() ? null : claim;
    }

    /**
     * SmartSpawner checks GriefPrevention itself before a break. Its hook is wrapped so canBreak allows player claims;
     * canOpenMenu/canStack still ask GriefPrevention. Reflection keeps SmartSpawner an optional plugin.
     */
    @SuppressWarnings("unchecked")
    private void wrapSmartSpawnerHook() {
        Plugin smartSpawner = plugin.getServer().getPluginManager().getPlugin("SmartSpawner");
        if (smartSpawner == null || !smartSpawner.isEnabled()) {
            return;
        }
        try {
            // Method handles resolve just these two methods; getMethod() would load every signature, some of which
            // reference optional plugins that aren't installed.
            ClassLoader loader = smartSpawner.getClass().getClassLoader();
            Class<?> managerType = Class.forName("github.nighter.smartspawner.hooks.IntegrationManager", false, loader);
            Object integrations = MethodHandles.publicLookup()
                    .findVirtual(smartSpawner.getClass(), "getIntegrationManager", MethodType.methodType(managerType))
                    .invoke(smartSpawner);
            List<Object> hooks = (List<Object>) MethodHandles.publicLookup()
                    .findVirtual(managerType, "getProtectionHooks", MethodType.methodType(List.class))
                    .invoke(integrations);
            Class<?> hookType = Class.forName("github.nighter.smartspawner.hooks.protections.ProtectionHook", true, loader);
            hooks.replaceAll(hook -> !hook.getClass().getSimpleName().equals("GriefPrevention") ? hook
                    : Proxy.newProxyInstance(hookType.getClassLoader(), new Class<?>[]{hookType}, (proxy, method, args) -> {
                        if (method.getName().equals("canBreak") && args != null && args[1] instanceof Location location
                                && raidableClaim(location) != null) {
                            return true;
                        }
                        try {
                            return method.invoke(hook, args);
                        } catch (InvocationTargetException exception) {
                            throw exception.getCause();
                        }
                    }));
        } catch (Throwable exception) {
            plugin.getLogger().log(Level.WARNING, "Could not make spawners raidable in SmartSpawner (updated plugin?)", exception);
        }
    }
}
