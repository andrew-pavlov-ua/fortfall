package io.github.andrew_pavlov_ua.fortfall;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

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
}
