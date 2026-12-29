package org.geysermc.hydraulic.util;

import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class PackUtilTest {
    private static final UUID HYDRAULIC = new UUID(1, 2);

    @TempDir
    private Path root;

    @Test
    void modsInTheSameJarGetTheirOwnPack() throws IOException {
        Files.writeString(this.root.resolve("file.txt"), "content");
        assertNotEquals(this.uuid("first"), this.uuid("second"));
    }

    @Test
    void packChangesWithTheMod() throws IOException {
        Files.writeString(this.root.resolve("file.txt"), "content");
        UUID before = this.uuid("first");
        assertEquals(before, this.uuid("first"));

        Files.writeString(this.root.resolve("file.txt"), "changed");
        assertNotEquals(before, this.uuid("first"));
    }

    @NotNull
    private UUID uuid(@NotNull String id) {
        return PackUtil.packUUID(new ModInfo(id, id, id, "1.0", null, List.of(this.root), List.of(), false), HYDRAULIC);
    }
}
