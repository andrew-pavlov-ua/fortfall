package io.github.andrew_pavlov_ua.fortfall.spawn;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.Villager;

import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/**
 * The capital's people: villagers wandering the plaza, streets and market (dressed by profession and biome, named,
 * never trading) and iron golem guards standing still at the gates. Positions are seeded, like the buildings.
 */
final class Townsfolk {
    static final List<String> LINES = List.of(
            "Welcome to the capital! The portal in the keep takes you to the wilds.",
            "They say the Crown's Heart is hidden out there. Crack it and the Crown is yours.",
            "Lost? Type /menu: everything's in there.",
            "Stars fall from the sky sometimes. Whoever holds the core gets Star Shards.",
            "Claim your land with a golden shovel... but claims don't stop TNT, friend.",
            "The vaults by the portal hold cases. Got a key?",
            "I sold my diamonds at the market for a fortune. /sell hand, they say.",
            "A clan watches your back. Ask at /clan.",
            "Wall your base with Reinforced Obsidian. Raiders hate it.",
            "Vote for the capital every day: /vote. The emperor rewards loyalty.",
            "My cousin left for the wilds and built a Fortress Heart. Haven't seen him since.",
            "The Emperor's banner flies over every gate. Long live FORTFALL!");
    private static final String[] NAMES = {"Aldric", "Brenna", "Cedric", "Dagny", "Edmund", "Freya", "Gareth", "Hilde", "Ivo", "Jorun",
            "Kasimir", "Linnea", "Magnus", "Nora", "Osric", "Petra", "Quill", "Runa", "Sigurd", "Tilda", "Ulric", "Vesna", "Wulf", "Ysolde"};
    private static final List<String> PROFESSIONS = List.of("armorer", "butcher", "cartographer", "cleric", "farmer", "fisherman",
            "fletcher", "leatherworker", "librarian", "mason", "shepherd", "toolsmith", "weaponsmith", "nitwit");
    private static final List<String> TYPES = List.of("plains", "taiga", "snow", "desert", "savanna", "jungle", "swamp");

    private Townsfolk() {}

    /** Spawns everyone; {@code mark} tags them so a rebuild removes them. */
    static void populate(World world, int fy, Consumer<Entity> mark) {
        Random random = new Random(7);
        int placed = 0;
        for (int tries = 0; placed < 36 && tries < 800; tries++) {
            // Mostly the plaza and the ring roads, some in the market district.
            double[] radii = {24, 31, 49, 63, 77, 86};
            double radius = radii[random.nextInt(radii.length)] + random.nextDouble() * 2 - 1;
            double angle = random.nextDouble() * Math.PI * 2;
            int x = (int) Math.round(radius * Math.sin(angle));
            int z = (int) Math.round(-radius * Math.cos(angle));
            if (!world.getBlockAt(x, fy, z).isSolid() || !world.getBlockAt(x, fy + 1, z).isEmpty() || !world.getBlockAt(x, fy + 2, z).isEmpty()) {
                continue;
            }
            int index = placed++;
            world.spawn(new Location(world, x + 0.5, fy + 1, z + 0.5, random.nextFloat() * 360, 0), Villager.class, v -> {
                v.setProfession(Registry.VILLAGER_PROFESSION.get(org.bukkit.NamespacedKey.minecraft(PROFESSIONS.get(index % PROFESSIONS.size()))));
                v.setVillagerType(Registry.VILLAGER_TYPE.get(org.bukkit.NamespacedKey.minecraft(TYPES.get(random.nextInt(TYPES.size())))));
                v.setVillagerLevel(2 + random.nextInt(4));
                v.setVillagerExperience(1); // keeps the profession without a job site
                v.setRecipes(List.of());     // never trades: no items leak into the economy
                v.customName(net.kyori.adventure.text.Component.text(NAMES[index % NAMES.length]));
                v.setCustomNameVisible(false); // shows when you look at them
                v.setInvulnerable(true);
                v.setRemoveWhenFarAway(false);
                v.setCanPickupItems(false);
                v.setAgeLock(true);
                mark.accept(v);
            });
        }
        // Guards: iron golems standing still either side of every gate.
        for (BlockFace face : List.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST)) {
            for (int depth : new int[]{CitadelBuilder.INNER + 6, CitadelBuilder.OUTER - 4}) {
                for (int side : new int[]{-1, 1}) {
                    int px = face.getModZ() != 0 ? 1 : 0;
                    int pz = face.getModX() != 0 ? 1 : 0;
                    int x = face.getModX() * depth + px * 4 * side;
                    int z = face.getModZ() * depth + pz * 4 * side;
                    if (!world.getBlockAt(x, fy + 1, z).isEmpty() || world.getBlockAt(x, fy, z).getType() == Material.AIR) {
                        continue;
                    }
                    Location at = new Location(world, x + 0.5, fy + 1, z + 0.5);
                    at.setDirection(new org.bukkit.util.Vector(face.getModX(), 0, face.getModZ())); // looking out of the city
                    world.spawn(at, IronGolem.class, g -> {
                        g.setAware(false); // stands guard: no wandering, no attacking
                        g.setPlayerCreated(true);
                        g.setInvulnerable(true);
                        g.setRemoveWhenFarAway(false);
                        g.customName(net.kyori.adventure.text.Component.text("Gate Guard"));
                        g.setCustomNameVisible(false);
                        mark.accept(g);
                    });
                }
            }
        }
    }
}
