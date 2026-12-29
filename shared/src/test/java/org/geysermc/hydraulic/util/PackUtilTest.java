package org.geysermc.hydraulic.util;

import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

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

    @Test
    void readsTheUUIDOfAPack() throws IOException {
        assertEquals("some-uuid", PackUtil.readPackUUID(this.pack("manifest.json", "{\"header\": {\"uuid\": \"some-uuid\"}}")));
    }

    @Test
    void damagedPacksHaveNoUUID() throws IOException {
        assertNull(PackUtil.readPackUUID(this.root.resolve("missing.mcpack")));
        assertNull(PackUtil.readPackUUID(Files.writeString(this.root.resolve("text.mcpack"), "not a zip")));
        assertNull(PackUtil.readPackUUID(this.pack("other.json", "{}")));
        assertNull(PackUtil.readPackUUID(this.pack("manifest.json", "")));
        assertNull(PackUtil.readPackUUID(this.pack("manifest.json", "{\"header\": {")));
        assertNull(PackUtil.readPackUUID(this.pack("manifest.json", "{}")));
    }

    @NotNull
    private Path pack(@NotNull String entry, @NotNull String content) throws IOException {
        Path pack = this.root.resolve("test.mcpack");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(pack))) {
            zip.putNextEntry(new ZipEntry(entry));
            zip.write(content.getBytes(StandardCharsets.UTF_8));
        }
        return pack;
    }

    @NotNull
    private UUID uuid(@NotNull String id) {
        return PackUtil.packUUID(new ModInfo(id, id, id, "1.0", null, List.of(this.root), List.of(), false), HYDRAULIC);
    }
}
