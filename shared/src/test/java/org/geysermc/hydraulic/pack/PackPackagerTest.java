package org.geysermc.hydraulic.pack;

import org.geysermc.pack.converter.PackConverter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.helpers.NOPLogger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;

class PackPackagerTest {
    @TempDir
    private Path root;

    @Test
    void emptyPackReplacesTheLastOne() throws IOException {
        Path pack = Files.createDirectories(this.root.resolve("pack"));
        Files.writeString(pack.resolve("manifest.json"), "{}");
        Path output = Files.writeString(this.root.resolve("mod.mcpack"), "the pack of an older version");

        new PackPackager().pack(new PackConverter(), pack, output, new PackLogListener(NOPLogger.NOP_LOGGER));

        assertFalse(Files.exists(output));
    }
}
