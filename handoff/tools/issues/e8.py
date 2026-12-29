import re
def ed(p,*r):
    s=open(p).read()
    for a,b in r:
        assert a in s,(p,a); s=s.replace(a,b)
    open(p,'w').write(s)
R='shared/src/main/java/org/geysermc/hydraulic/'
ed(R+'util/IOUtil.java',('public class IOUtil {\n','''public class IOUtil {
    /**
     * Opens a text file of a mod. Like the game, this replaces what isn't valid UTF-8 instead of
     * failing, as mods can have e.g. a comment or an author's name in another encoding.
     *
     * @param file the file
     * @return the reader
     * @throws IOException if the file can't be opened
     */
    @NotNull
    public static BufferedReader reader(@NotNull Path file) throws IOException {
        return new BufferedReader(new InputStreamReader(Files.newInputStream(file), StandardCharsets.UTF_8));
    }

'''))
s=open(R+'util/IOUtil.java').read()
s=re.sub(r'(import .*;\n\s*)+','''import org.jetbrains.annotations.NotNull;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;

''',s,count=1)
open(R+'util/IOUtil.java','w').write(s)
ed(R+'util/ModTranslations.java',
('''                        if (Files.isRegularFile(file)) {
                            read(file, translations);
                        }
''','''                        if (Files.isRegularFile(file)) {
                            read(mod, file, translations);
                        }
'''),
('''    private static void read(@NotNull Path file, @NotNull Map<String, String> translations) throws IOException {
        try (Reader reader = Files.newBufferedReader(file)) {
            JsonObject language = Constants.GSON.fromJson(reader, JsonObject.class);
''','''    private static void read(@NotNull ModInfo mod, @NotNull Path file, @NotNull Map<String, String> translations) {
        try (Reader reader = IOUtil.reader(file)) {
            JsonObject language = Constants.GSON.fromJson(reader, JsonObject.class);
            if (language == null) {
                return; // The file is empty
            }

'''),
('''                }
            });
        }
''','''                }
            });
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not read the translations in {} of mod {}", file, mod.id(), e);
        }
'''))
s=open(R+'block/obj/ObjModels.java').read()
s=s.replace('ObjFile.read(Files.readAllLines(file), obj','ObjFile.read(readLines(file), obj').replace('ObjFile.readMaterials(Files.readAllLines(file))','ObjFile.readMaterials(readLines(file))')
s=s.replace('''    @Nullable
    private static Path file(ModInfo''','''    private static List<String> readLines(Path file) throws IOException {
        try (BufferedReader reader = IOUtil.reader(file)) {
            return reader.lines().toList();
        }
    }

    @Nullable
    private static Path file(ModInfo''')
s=s.replace('import java.nio.file.Files;\n','').replace('import java.io.IOException;','import java.io.BufferedReader;\nimport java.io.IOException;').replace('import org.geysermc.hydraulic.util.ImageUtil;','import org.geysermc.hydraulic.util.IOUtil;\nimport org.geysermc.hydraulic.util.ImageUtil;')
open(R+'block/obj/ObjModels.java','w').write(s)
ed(R+'particle/ParticlePackModule.java',('Files.newBufferedReader(file)','IOUtil.reader(file)'),('import org.geysermc.hydraulic.util.ImageUtil;','import org.geysermc.hydraulic.util.IOUtil;\nimport org.geysermc.hydraulic.util.ImageUtil;'))
ed('fabric/src/main/java/org/geysermc/hydraulic/fabric/FabricUtil.java',('Files.newBufferedReader(fmjPath)','IOUtil.reader(fmjPath)'))
ed('shared/src/test/java/org/geysermc/hydraulic/util/ModTranslationsTest.java',('    private void write(','''    @Test
    void oneBrokenFileDoesNotHideTheOthers() throws IOException {
        this.write("a_empty", "en_us", "");
        this.write("b_broken", "en_us", "{\\"key\\": ");
        this.write("c_other", "en_us", "{\\"container.other.crate\\": \\"Crate\\"}");
        this.write("d_latin", "en_us", "");
        Files.write(this.root.resolve("assets/d_latin/lang/en_us.json"), "{\\"key.latin\\": \\"Caf\\u00e9\\"}".getBytes(StandardCharsets.ISO_8859_1));

        ModInfo mod = new ModInfo("first", "first", "First", "1.0", null, List.of(this.root), List.of(), false);
        assertEquals(Map.of("container.other.crate", "Crate", "key.latin", "Caf\\ufffd"), ModTranslations.read(List.of(mod), "en_us"));
    }

    private void write('''),('import java.nio.file.Files;','import java.nio.charset.StandardCharsets;\nimport java.nio.file.Files;'))
