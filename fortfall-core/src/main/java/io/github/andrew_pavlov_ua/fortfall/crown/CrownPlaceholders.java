package io.github.andrew_pavlov_ua.fortfall.crown;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** %fortfall_crown% (who wears it), %fortfall_power% (your Fortress Power), %fortfall_crowned% (👑 if it's you), %fortfall_journey% (next Starter Journey step). */
public final class CrownPlaceholders extends PlaceholderExpansion {
    private final FortfallPlugin plugin;

    public CrownPlaceholders(FortfallPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "fortfall";
    }

    @Override
    public @NotNull String getAuthor() {
        return "FORTFALL";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true; // survives /papi reload
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        var holder = plugin.crown().holder();
        return switch (params) {
            case "crown" -> {
                String name = holder == null ? null : Bukkit.getOfflinePlayer(holder).getName();
                yield name == null ? "nobody yet" : name;
            }
            case "power" -> {
                var heart = player == null ? null : plugin.hearts().store().of(player.getUniqueId());
                yield heart == null ? "no Heart" : String.format("%,d", Crown.power(heart));
            }
            case "crowned" -> player != null && player.getUniqueId().equals(holder) ? "👑" : "";
            case "clan" -> {
                var clan = player == null ? null : plugin.clans().of(player.getUniqueId());
                yield clan == null ? "none" : "[" + clan.tag() + "] " + clan.name();
            }
            case "journey" -> player == null ? "" : plugin.journey().sidebar(player.getUniqueId());
            default -> null;
        };
    }
}
