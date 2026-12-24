package org.geysermc.hydraulic.util;

import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.asm.ClassInfo;
import org.geysermc.conduit.asm.ClassScanner;
import org.geysermc.conduit.asm.ConduitClassLoader;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.net.URL;
import java.util.Arrays;
import java.util.List;

/**
 * Reads the class files of a mod.
 */
public final class ModClasses {
    private ModClasses() {
    }

    /**
     * Lists the mod's own classes. The code of a mod also has the jars of all other mods, which take long to go through.
     *
     * @param code the code of the mod
     * @return the classes
     */
    @NotNull
    public static List<ClassInfo> list(@NotNull ConduitContext code) {
        ConduitClassLoader allJars = code.classLoader();
        URL[] ownJars = Arrays.stream(allJars.getURLs()).filter(jar -> !allJars.isContextJar(jar)).toArray(URL[]::new);
        try (ConduitClassLoader loader = new ConduitClassLoader(ownJars)) {
            return ClassScanner.scanAll(loader);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Reads a class, which can also be one of another mod.
     *
     * @param code the code of the mod
     * @param className the name of the class, with slashes
     * @return the class, or {@code null} if it doesn't exist here, like the ones that only the client has
     */
    @Nullable
    public static ClassModel read(@NotNull ConduitContext code, @NotNull String className) {
        try (InputStream type = code.classLoader().getResourceAsStream(className + ".class")) {
            return type == null ? null : ClassFile.of().parse(type.readAllBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
