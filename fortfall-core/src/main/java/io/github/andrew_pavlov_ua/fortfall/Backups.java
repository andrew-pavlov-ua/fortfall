package io.github.andrew_pavlov_ua.fortfall;

import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Zips the worlds and plugin data (balances, ranks, claims, orders, spawners) into backups/auto every few hours,
 * keeping the newest few. Saving is paused while zipping so the files are consistent.
 * shortcut: plugin databases (SQLite/H2) are copied while open, which is fine between writes but not guaranteed.
 */
public final class Backups {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final JavaPlugin plugin;
    private boolean running;

    public Backups(JavaPlugin plugin) {
        this.plugin = plugin;
        long hours = plugin.getConfig().getLong("backups.every-hours", 6);
        if (hours > 0) {
            long ticks = hours * 60 * 60 * 20;
            // Counted from the newest zip, not from start-up: a server restarted every few hours would otherwise never back up.
            Path dir = plugin.getServer().getWorldContainer().toPath().resolve("backups").resolve("auto");
            long age = ageTicks(dir);
            long first = age < 0 ? Math.min(ticks, 60 * 60 * 20) : Math.max(10 * 60 * 20, ticks - age); // none yet: after an hour
            plugin.getServer().getScheduler().runTaskTimer(plugin, () -> run(null), first, ticks);
        }
    }

    /** Starts a backup; false if one is already running. Must be called on the main thread. */
    public boolean run(CommandSender requester) {
        if (running) {
            return false;
        }
        running = true;
        Server server = plugin.getServer();
        server.dispatchCommand(server.getConsoleSender(), "save-off");
        server.dispatchCommand(server.getConsoleSender(), "save-all flush");
        Path root = server.getWorldContainer().toPath().toAbsolutePath().normalize();
        Set<Path> sources = new LinkedHashSet<>();
        for (World world : server.getWorlds()) {
            sources.add(world.getWorldFolder().toPath().toAbsolutePath().normalize());
        }
        sources.add(root.resolve("plugins"));
        Path dir = root.resolve("backups").resolve("auto");
        Path zip = dir.resolve(LocalDateTime.now().format(STAMP) + ".zip");
        server.getScheduler().runTaskAsynchronously(plugin, () -> {
            String result;
            try {
                Files.createDirectories(dir);
                write(root, List.copyOf(sources), zip);
                prune(dir, plugin.getConfig().getInt("backups.keep", 8));
                result = "Backup saved: " + root.relativize(zip) + " (" + Files.size(zip) / (1024 * 1024) + " MB)";
            } catch (IOException | RuntimeException exception) {
                plugin.getLogger().log(Level.SEVERE, "Backup failed", exception);
                result = "Backup FAILED: " + exception.getMessage();
            }
            String message = result;
            server.getScheduler().runTask(plugin, () -> {
                server.dispatchCommand(server.getConsoleSender(), "save-on");
                running = false;
                plugin.getLogger().info(message);
                if (requester != null) {
                    requester.sendPlainMessage(message);
                }
            });
        });
        return true;
    }

    /** Ticks since the newest backup zip, or -1 when there is none. */
    private static long ageTicks(Path dir) {
        try (Stream<Path> zips = Files.list(dir)) {
            long newest = zips.filter(p -> p.getFileName().toString().endsWith(".zip"))
                    .mapToLong(p -> p.toFile().lastModified()).max().orElse(-1);
            return newest < 0 ? -1 : (System.currentTimeMillis() - newest) / 50;
        } catch (IOException missing) {
            return -1;
        }
    }

    static void write(Path root, List<Path> sources, Path zip) throws IOException {
        Path partial = zip.resolveSibling(zip.getFileName() + ".part");
        Set<String> written = new java.util.HashSet<>(); // Paper 26 keeps the other dimensions inside world/, so sources overlap
        try (OutputStream out = Files.newOutputStream(partial); ZipOutputStream zipOut = new ZipOutputStream(out)) {
            for (Path source : sources) {
                if (!Files.exists(source)) {
                    continue;
                }
                try (Stream<Path> files = Files.walk(source)) {
                    for (Path file : (Iterable<Path>) files::iterator) {
                        String name = root.relativize(file).toString().replace('\\', '/');
                        if (Files.isRegularFile(file) && keep(root, file) && written.add(name)) {
                            zipOut.putNextEntry(new ZipEntry(name));
                            Files.copy(file, zipOut);
                            zipOut.closeEntry();
                        }
                    }
                }
            }
        }
        Files.move(partial, zip); // a .zip in the folder is always complete
    }

    /** Plugin jars and caches are re-downloaded by deploy.sh, so only data is kept. */
    static boolean keep(Path root, Path file) {
        String path = root.relativize(file).toString().replace('\\', '/');
        return !path.endsWith(".jar") && !path.endsWith("session.lock") && !path.contains("/.paper-remapped/")
                && !path.startsWith("backups/") && !path.contains("/logs/");
    }

    private static void prune(Path dir, int keep) throws IOException {
        try (Stream<Path> zips = Files.list(dir)) {
            List<Path> sorted = zips.filter(p -> p.getFileName().toString().endsWith(".zip")).sorted().toList();
            for (int i = 0; i < sorted.size() - Math.max(1, keep); i++) {
                Files.delete(sorted.get(i));
            }
        }
    }
}
