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

class PathShortenerTest {
    private static final String LONG_NAME = "long_".repeat(20) + "name";

    @TempDir
    private Path pack;

    @Test
    void renamesFilesAndTheirReferences() throws IOException {
        write("textures/blocks/test/" + LONG_NAME + ".png", "image");
        write("textures/blocks/test/short.png", "other image");
        write("textures/terrain_texture.json", "{\"a\": \"textures/blocks/test/" + LONG_NAME + "\", \"b\": \"textures/blocks/test/short\"}");

        PathShortener.shorten(this.pack);

        String shortened = files("textures/blocks").stream().filter(path -> !path.contains("short")).findFirst().orElseThrow();
        assertTrue(shortened.length() < 80 && shortened.startsWith("textures/blocks/") && shortened.endsWith(".png"), shortened);
        assertEquals("image", Files.readString(this.pack.resolve(shortened)));
        assertEquals("{\"a\": \"" + shortened.replace(".png", "") + "\", \"b\": \"textures/blocks/test/short\"}",
                Files.readString(this.pack.resolve("textures/terrain_texture.json")));
    }

    @Test
    void changesReferencesInRenamedFiles() throws IOException {
        write("textures/entity/test/" + LONG_NAME + ".png", "image");
        write("entity/test." + LONG_NAME + ".json", "\"textures/entity/test/" + LONG_NAME + "\"");

        PathShortener.shorten(this.pack);

        String texture = files("textures").getFirst();
        assertEquals("\"" + texture.replace(".png", "") + "\"", Files.readString(this.pack.resolve(files("entity").getFirst())));
    }

    @Test
    void keepsShortPaths() throws IOException {
        write("models/blocks/test.json", "{}");
        PathShortener.shorten(this.pack);
        assertEquals(List.of("models/blocks/test.json"), files("models"));
    }

    private void write(String path, String content) throws IOException {
        Path file = this.pack.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private List<String> files(String directory) throws IOException {
        try (Stream<Path> files = Files.walk(this.pack.resolve(directory))) {
            return files.filter(Files::isRegularFile).map(file -> this.pack.relativize(file).toString().replace('\\', '/')).toList();
        }
    }
}
