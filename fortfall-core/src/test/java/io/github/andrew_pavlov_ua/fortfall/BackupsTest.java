package io.github.andrew_pavlov_ua.fortfall;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BackupsTest {
    private static final Path ROOT = Path.of("/srv/mc");

    @Test
    void keepsWorldAndPluginData() {
        assertTrue(Backups.keep(ROOT, ROOT.resolve("world/region/r.0.0.mca")));
        assertTrue(Backups.keep(ROOT, ROOT.resolve("plugins/Essentials/userdata/x.yml")));
        assertTrue(Backups.keep(ROOT, ROOT.resolve("plugins/LuckPerms/luckperms-h2-v2.mv.db")));
    }

    @Test
    void skipsJarsLocksLogsAndOldBackups() {
        assertFalse(Backups.keep(ROOT, ROOT.resolve("plugins/LuckPerms-Bukkit-5.5.87.jar")));
        assertFalse(Backups.keep(ROOT, ROOT.resolve("world/session.lock")));
        assertFalse(Backups.keep(ROOT, ROOT.resolve("plugins/AuctionHouse/logs/a.log")));
        assertFalse(Backups.keep(ROOT, ROOT.resolve("backups/auto/old.zip")));
        assertFalse(Backups.keep(ROOT, ROOT.resolve("plugins/.paper-remapped/x.jar")));
    }

    @Test
    void overlappingWorldFoldersAreZippedOnce(@org.junit.jupiter.api.io.TempDir Path root) throws Exception {
        // Paper 26 keeps the Nether, End and the capital inside world/, and each is also listed as its own world
        Path nether = root.resolve("world/dimensions/minecraft/the_nether");
        Files.createDirectories(nether);
        Files.writeString(nether.resolve("level.dat"), "x");
        Files.writeString(root.resolve("world/level.dat"), "y");
        Path zip = root.resolve("out.zip");
        Backups.write(root, List.of(root.resolve("world"), nether), zip);
        try (ZipFile file = new ZipFile(zip.toFile())) {
            assertEquals(2, file.size());
        }
    }
}
