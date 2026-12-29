p='shared/src/main/java/org/geysermc/hydraulic/pack/PackPackager.java'
s=open(p).read()
s=s.replace('''        // Ignore empty packs
''','''        // The mod's last version can have left a pack here, which would be used if there's nothing to replace it
        Files.deleteIfExists(outputPath);

        // Ignore empty packs
''')
open(p,'w').write(s)
p='shared/src/main/java/org/geysermc/hydraulic/pack/PackManager.java'
s=open(p).read()
s=s.replace('''            LOGGER.error("Failed to export pack for mod {}", mod.id(), ex);
        }
''','''            LOGGER.error("Failed to export pack for mod {}", mod.id(), ex);
            return false;
        }
''')
open(p,'w').write(s)
open('shared/src/test/java/org/geysermc/hydraulic/pack/PackPackagerTest.java','w').write('''package org.geysermc.hydraulic.pack;

import org.geysermc.pack.converter.PackConverter;
import org.geysermc.pack.converter.util.LogListener;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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

        new PackPackager().pack(new PackConverter(), pack, output, LogListener.EMPTY);

        assertFalse(Files.exists(output));
    }
}
''')
