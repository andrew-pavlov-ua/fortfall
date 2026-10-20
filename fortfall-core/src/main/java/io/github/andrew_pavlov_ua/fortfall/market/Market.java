package io.github.andrew_pavlov_ua.fortfall.market;

import io.github.andrew_pavlov_ua.fortfall.FortfallPlugin;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;

/**
 * Live server prices: every sale pushes that item's price down, and it recovers over time. "Pressure" is the dollar
 * value (at full price) sold recently; it halves every {@code market.recovery-hours}. When pressure reaches
 * {@code market.halve-at}, the price is half; it never drops below {@code market.floor-percent}. Prices stay whole dollars.
 */
public final class Market {
    private final FortfallPlugin plugin;
    private final File file;
    private final Map<Material, Double> pressure = new EnumMap<>(Material.class);
    private long updated = System.currentTimeMillis();
    private boolean dirty;

    public Market(FortfallPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "market.yml");
        YamlConfiguration data = YamlConfiguration.loadConfiguration(file);
        updated = data.getLong("updated", updated);
        ConfigurationSection section = data.getConfigurationSection("pressure");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                Material material = Material.matchMaterial(key);
                if (material != null) {
                    pressure.put(material, section.getDouble(key));
                }
            }
        }
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (dirty) {
                save();
            }
        }, 6000L, 6000L);
    }

    /** Price multiplier, 1.0 = full price. */
    public double multiplier(Material material) {
        decay();
        return multiplier(pressure.getOrDefault(material, 0.0), halveAt(), floor());
    }

    static double multiplier(double pressure, double halveAt, double floor) {
        return Math.max(floor, 1 / (1 + pressure / halveAt));
    }

    /** Today's price for one item whose full price is {@code base}, in cents (bulk blocks are worth less than $1). */
    public double price(Material material, double base) {
        return price(base, multiplier(material));
    }

    static double price(double base, double multiplier) {
        return Math.max(0.01, Math.round(base * multiplier * 100) / 100.0);
    }

    /** Called after a sale: the more of it is sold, the cheaper it gets. */
    public void sold(Material material, double base, int amount) {
        decay();
        pressure.merge(material, base * amount, Double::sum);
        dirty = true;
    }

    /** Percent change from full price, e.g. -12 (0 when untouched). */
    public int percent(Material material) {
        return (int) Math.round((multiplier(material) - 1) * 100);
    }

    private void decay() {
        long now = System.currentTimeMillis();
        double hours = (now - updated) / 3_600_000.0;
        if (hours <= 0) {
            return;
        }
        double factor = Math.pow(0.5, hours / plugin.getConfig().getDouble("market.recovery-hours", 6));
        pressure.replaceAll((m, p) -> p * factor);
        pressure.values().removeIf(p -> p < 1);
        updated = now;
        dirty = true;
    }

    private double halveAt() {
        return plugin.getConfig().getDouble("market.halve-at", 150000);
    }

    private double floor() {
        return plugin.getConfig().getDouble("market.floor-percent", 40) / 100;
    }

    public void save() {
        YamlConfiguration data = new YamlConfiguration();
        data.set("updated", updated);
        pressure.forEach((m, p) -> data.set("pressure." + m.name(), Math.round(p)));
        try {
            data.save(file);
            dirty = false;
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save market.yml: " + exception.getMessage());
        }
    }
}
