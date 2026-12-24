package org.geysermc.hydraulic.util;

import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.asm.ClassInfo;
import org.geysermc.hydraulic.entity.TestMod;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModClassesTest {
    private static final String OWN = "org/geysermc/hydraulic/fabric/test/menu/MachineMenu";
    private static final String OTHER = "org/geysermc/hydraulic/util/ModClassesTest";

    @Test
    void listsOnlyTheClassesOfTheModButReadsAll() throws Exception {
        Path otherMod = Files.createTempFile("other-mod", ".jar");
        otherMod.toFile().deleteOnExit();
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(otherMod))) {
            jar.putNextEntry(new JarEntry(OTHER + ".class"));
            jar.write(ModClassesTest.class.getResourceAsStream("ModClassesTest.class").readAllBytes());
        }

        try (ConduitContext code = TestMod.context()) {
            code.addContextJar(otherMod);
            List<String> classes = ModClasses.list(code).stream().map(ClassInfo::name).toList();

            assertTrue(classes.contains(OWN));
            assertFalse(classes.contains(OTHER));
            assertNotNull(ModClasses.read(code, OTHER));
            assertNull(ModClasses.read(code, "does/not/Exist"));
        }
    }
}
