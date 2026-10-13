package io.github.andrew_pavlov_ua.fortfall.raid;

import java.util.UUID;

/** A Reinforced Obsidian block's state, stored as "uuid;hits" in the chunk. */
public record Reinforced(UUID owner, int hits) {

    public Reinforced hit() {
        return new Reinforced(owner, hits - 1);
    }

    public boolean destroyed() {
        return hits <= 0;
    }

    public String encode() {
        return owner + ";" + hits;
    }

    public static Reinforced parse(String raw) {
        int split = raw.indexOf(';');
        return new Reinforced(UUID.fromString(raw.substring(0, split)), Integer.parseInt(raw.substring(split + 1)));
    }
}
