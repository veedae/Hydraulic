package org.geysermc.hydraulic.pack;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LongPathsTest {
    private static final String LONG = "textures/blocks/example/palettes/stone_types/alternatives/polished_andesite_cut_basketweave";
    private static final String SHORT = "textures/blocks/example/andesite";

    @Test
    void longPathsAreShortenedWhereverTheyAreUsed(@TempDir Path pack) throws IOException {
        Path terrain = pack.resolve("textures/terrain_texture.json");
        Files.createDirectories(pack.resolve(LONG).getParent());
        Files.createFile(pack.resolve(LONG + ".png"));
        Files.createFile(pack.resolve(SHORT + ".png"));
        Files.writeString(terrain, "{\"a\": \"" + LONG + "\", \"b\": \"" + SHORT + "\", \"c\": \"" + LONG + ".png\"}");

        LongPaths.shorten(pack);

        List<String> references = Stream.of(Files.readString(terrain).split("\"")).filter(text -> text.contains("/")).toList();
        assertTrue(references.getFirst().length() < 75, references.getFirst());
        assertTrue(Files.exists(pack.resolve(references.getFirst() + ".png")));
        assertEquals(SHORT, references.get(1));
        assertEquals(references.getFirst() + ".png", references.get(2));
    }
}
