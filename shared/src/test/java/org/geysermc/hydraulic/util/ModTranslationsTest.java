package org.geysermc.hydraulic.util;

import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModTranslationsTest {
    @TempDir
    private Path root;

    @Test
    void readsEveryNamespace() throws IOException {
        this.write("first", "en_us", "{\"block.first.lamp\": \"Lamp\", \"formatted\": [{\"text\": \"Fancy\"}]}");
        this.write("second", "en_us", "{\"container.second.crate\": \"Crate\"}");
        this.write("second", "de_de", "{\"container.second.crate\": \"Kiste\"}");

        ModInfo mod = new ModInfo("first", "first", "First", "1.0", null, List.of(this.root), List.of(), false);
        assertEquals(Map.of("block.first.lamp", "Lamp", "container.second.crate", "Crate"), ModTranslations.read(List.of(mod), "en_us"));
        assertEquals(Map.of("container.second.crate", "Kiste"), ModTranslations.read(List.of(mod), "de_de"));
        assertEquals(Map.of(), ModTranslations.read(List.of(mod), "fr_fr"));
    }

    private void write(String namespace, String locale, String content) throws IOException {
        Path directory = Files.createDirectories(this.root.resolve("assets").resolve(namespace).resolve("lang"));
        Files.writeString(directory.resolve(locale + ".json"), content);
    }
}
