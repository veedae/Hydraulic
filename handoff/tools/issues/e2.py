p='shared/src/main/java/org/geysermc/hydraulic/util/PackUtil.java'
s=open(p).read()
s=s.replace('''    private static UUID hydraulicUUID() {''','''    /**
     * Reads the uuid in the manifest of a converted pack.
     *
     * @param pack the pack's file
     * @return the uuid, or {@code null} if there is no pack there or it's damaged
     */
    @Nullable
    public static String readPackUUID(@NotNull Path pack) {
        try (ZipFile zip = new ZipFile(pack.toFile())) {
            ZipEntry manifest = zip.getEntry("manifest.json");
            if (manifest == null) {
                return null;
            }

            try (Reader reader = new InputStreamReader(zip.getInputStream(manifest), StandardCharsets.UTF_8)) {
                return GsonHelper.getAsString(GsonHelper.getAsJsonObject(GsonHelper.parse(reader), "header"), "uuid");
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static UUID hydraulicUUID() {''',1)
s=s.replace('''import net.kyori.adventure.key.Key;
''','''import net.kyori.adventure.key.Key;
import net.minecraft.util.GsonHelper;
''').replace('''import org.jetbrains.annotations.NotNull;
''','''import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
''').replace('''import java.io.OutputStream;
''','''import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
''').replace('''import java.util.stream.Stream;
''','''import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
''')
open(p,'w').write(s)
p='shared/src/main/java/org/geysermc/hydraulic/pack/PackListener.java'
s=open(p).read()
a=s.index('        // Read the uuid from the pack manifest'); b=s.index('        return !modUUID.equals(packUUID);')
s=s[:a]+'''        String packUUID = PackUtil.readPackUUID(packPath);
        return packUUID == null || !packUUID.equals(PackUtil.getPackUUID(mod).toString());'''+s[b+len('        return !modUUID.equals(packUUID);'):]
for l in ['com.google.gson.Gson','org.geysermc.pack.bedrock.resource.Manifest','java.io.IOException','java.io.InputStream','java.io.InputStreamReader','java.util.zip.ZipFile']:
    s=s.replace('import '+l+';\n','')
s=s.replace('    private static final Gson GSON = new Gson();\n','').replace('import org.slf4j.Logger;\n\n\nimport','import org.slf4j.Logger;\n\nimport')
open(p,'w').write(s)
p='shared/src/test/java/org/geysermc/hydraulic/util/PackUtilTest.java'
s=open(p).read()
s=s.replace('''    @NotNull
    private UUID uuid(''','''    @Test
    void readsTheUUIDOfAPack() throws IOException {
        assertEquals("some-uuid", PackUtil.readPackUUID(this.pack("manifest.json", "{\\"header\\": {\\"uuid\\": \\"some-uuid\\"}}")));
    }

    @Test
    void damagedPacksHaveNoUUID() throws IOException {
        assertNull(PackUtil.readPackUUID(this.root.resolve("missing.mcpack")));
        assertNull(PackUtil.readPackUUID(Files.writeString(this.root.resolve("text.mcpack"), "not a zip")));
        assertNull(PackUtil.readPackUUID(this.pack("other.json", "{}")));
        assertNull(PackUtil.readPackUUID(this.pack("manifest.json", "")));
        assertNull(PackUtil.readPackUUID(this.pack("manifest.json", "{\\"header\\": {")));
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
    private UUID uuid(''').replace('''import java.nio.file.Files;''','''import java.nio.charset.StandardCharsets;
import java.nio.file.Files;''').replace('''import java.util.UUID;
''','''import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
''').replace('assertNotEquals;\n','assertNotEquals;\nimport static org.junit.jupiter.api.Assertions.assertNull;\n')
open(p,'w').write(s)
