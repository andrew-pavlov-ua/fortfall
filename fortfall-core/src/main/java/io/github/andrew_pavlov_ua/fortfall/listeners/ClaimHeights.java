package io.github.andrew_pavlov_ua.fortfall.listeners;

import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.ClaimPermission;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import me.ryanhamshire.GriefPrevention.events.ClaimCreatedEvent;
import me.ryanhamshire.GriefPrevention.events.ClaimPermissionCheckEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockEvent;
import org.bukkit.event.player.PlayerBucketEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.Locale;

/**
 * Claims protect a height range the owner declares, not the whole column: GriefPrevention alone protects up to the
 * sky. The range comes from the two corners clicked with the shovel (the low and the high one), and the owner changes
 * it with /claim height <blocks above the ground> and /claim deep <blocks below the ground>. Outside the range anyone
 * may build and break. Admin claims (the capital) stay protected to the sky.
 */
public final class ClaimHeights implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    static final int MIN_HEIGHT = 8;
    private final JavaPlugin plugin;
    private final File file;
    private final YamlConfiguration data;

    public ClaimHeights(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "claim-heights.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    // Not ignoreCancelled: GP marks the check cancelled exactly when it denies, which is the case we override.
    @EventHandler
    public void onPermissionCheck(ClaimPermissionCheckEvent event) {
        Claim claim = root(event.getClaim());
        if (claim.isAdminClaim() || event.getRequiredPermission() != ClaimPermission.Build) {
            return;
        }
        Block block = event.getTriggeringEvent() instanceof BlockEvent blockEvent ? blockEvent.getBlock()
                : event.getTriggeringEvent() instanceof PlayerBucketEvent bucket ? bucket.getBlock() : null;
        if (block != null && (block.getY() > top(claim) || block.getY() < bottom(claim))) {
            event.setDenialReason(null); // outside the declared range: open to everyone
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClaimCreated(ClaimCreatedEvent event) {
        Claim claim = event.getClaim();
        if (claim.isAdminClaim() || claim.parent != null) {
            return;
        }
        int top = top(claim); // stores the range from the shovel corners
        if (event.getCreator() instanceof Player player) {
            player.sendMessage(MM.deserialize("<gray>Your claim protects from <white>Y " + bottom(claim) + "</white> up to <white>Y " + top
                    + "</white>, set by the low and high corners you clicked. Change it with <yellow>/claim height <blocks></yellow> (above the ground)"
                    + " and <yellow>/claim deep <blocks></yellow> (below it)."));
        }
    }

    /** /claim height|deep [blocks]: show or set the claim's range. Runs before ClaimCommands' rewrite. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String[] parts = event.getMessage().trim().split(" +");
        String label = parts[0].toLowerCase(Locale.ROOT);
        if (parts.length < 2 || !(label.equals("/claim") || label.equals("/griefprevention:claim"))) {
            return;
        }
        boolean height = parts[1].equalsIgnoreCase("height");
        if (!height && !parts[1].equalsIgnoreCase("deep")) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        Claim found = GriefPrevention.instance.dataStore.getClaimAt(player.getLocation(), true, null);
        if (found == null || found.isAdminClaim()) {
            player.sendMessage(MM.deserialize("<red>Stand in your claim first."));
            return;
        }
        Claim claim = root(found);
        int ground = ground(claim);
        if (parts.length == 2) {
            player.sendMessage(MM.deserialize("<gray>This claim protects from <white>Y " + bottom(claim) + "</white> (" + (ground - bottom(claim))
                    + " below the ground) up to <white>Y " + top(claim) + "</white> (" + (top(claim) - ground) + " above it). Outside that anyone can build."));
            return;
        }
        if (!player.getUniqueId().equals(claim.getOwnerID())) {
            player.sendMessage(MM.deserialize("<red>Only the claim's owner can change its height."));
            return;
        }
        int min = height ? MIN_HEIGHT : 0;
        int max = plugin.getConfig().getInt(height ? "claim-height.max" : "claim-height.max-depth", 128);
        Integer blocks = parseHeight(parts[2], min, max);
        if (blocks == null) {
            player.sendMessage(MM.deserialize("<red>" + (height ? "Height" : "Depth") + " must be a number from " + min + " to " + max + "."));
            return;
        }
        if (height) {
            data.set(claim.getID() + ".top", ground + blocks);
        } else {
            int bottom = Math.max(claim.getLesserBoundaryCorner().getWorld().getMinHeight(), ground - blocks);
            data.set(claim.getID() + ".bottom", bottom);
            if (bottom < claim.getLesserBoundaryCorner().getBlockY()) {
                GriefPrevention.instance.dataStore.extendClaim(claim, bottom); // GP itself treats below its corner as unclaimed
            }
        }
        save();
        player.sendMessage(MM.deserialize("<green>Claim range set: protected from <white>Y " + bottom(claim) + "</white> up to <white>Y " + top(claim) + "</white>."));
    }

    /** The requested blocks, or null when it isn't a whole number from min to max. */
    static @Nullable Integer parseHeight(String text, int min, int max) {
        try {
            int blocks = Integer.parseInt(text);
            return blocks >= min && blocks <= max ? blocks : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /**
     * The shovel's range: GP keeps the higher clicked corner as the claim's top Y and sinks both by its
     * extend-into-ground distance, so add that back. A flat claim still covers MIN_HEIGHT blocks.
     */
    static int topFromCorners(int lowerY, int upperY, int extendIntoGround) {
        return Math.max(upperY + extendIntoGround, lowerY + extendIntoGround + MIN_HEIGHT);
    }

    private int top(Claim claim) {
        String path = claim.getID() + ".top";
        if (!data.contains(path)) {
            data.set(path, topFromCorners(claim.getLesserBoundaryCorner().getBlockY(), claim.getGreaterBoundaryCorner().getBlockY(),
                    GriefPrevention.instance.config_claims_claimsExtendIntoGroundDistance));
            save();
        }
        return data.getInt(path);
    }

    /** Declared bottom, never above where GP's own claim starts (GP extends claims down as the owner builds). */
    private int bottom(Claim claim) {
        int gp = claim.getLesserBoundaryCorner().getBlockY();
        return data.contains(claim.getID() + ".bottom") ? Math.max(gp, data.getInt(claim.getID() + ".bottom")) : gp;
    }

    /** Ground level at the claim's centre, measured once and remembered so building a tower can't raise it. */
    private int ground(Claim claim) {
        String path = claim.getID() + ".ground";
        if (!data.contains(path)) {
            Location low = claim.getLesserBoundaryCorner(), high = claim.getGreaterBoundaryCorner();
            data.set(path, low.getWorld().getHighestBlockYAt((low.getBlockX() + high.getBlockX()) / 2, (low.getBlockZ() + high.getBlockZ()) / 2));
            save();
        }
        return data.getInt(path);
    }

    private static Claim root(Claim claim) {
        return claim.parent != null ? claim.parent : claim;
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save claim-heights.yml: " + exception.getMessage());
        }
    }
}
