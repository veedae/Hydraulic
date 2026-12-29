package org.geysermc.hydraulic.client;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * The classes of vanilla's client that the code of mods needs, which a server doesn't have.
 */
public final class VanillaClasses {
    private static final String CLASS = ".class";

    // Internal name -> class file
    private final Map<String, byte[]> classes = new HashMap<>();

    /**
     * Reads the classes.
     *
     * @param vanillaPack the file with the parts of the client that are kept
     */
    public VanillaClasses(@NotNull Path vanillaPack) {
        try (ZipFile zip = new ZipFile(vanillaPack.toFile())) {
            for (ZipEntry entry : zip.stream().filter(entry -> entry.getName().endsWith(CLASS)).toList()) {
                this.classes.put(entry.getName().substring(0, entry.getName().length() - CLASS.length()), zip.getInputStream(entry).readAllBytes());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Gets the file of a class.
     *
     * @param name the internal name of the class
     * @return the class file, or null if there is no such class or it isn't kept
     */
    public byte @Nullable [] get(@NotNull String name) {
        return this.classes.get(name);
    }
}
