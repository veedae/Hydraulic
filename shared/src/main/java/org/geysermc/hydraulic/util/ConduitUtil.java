package org.geysermc.hydraulic.util;

import org.geysermc.conduit.ConduitContext;
import org.geysermc.hydraulic.HydraulicImpl;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.jetbrains.annotations.NotNull;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;

/**
 * Utilities for scanning the code of mods.
 */
public final class ConduitUtil {
    private static final List<String> NESTED_JARS = List.of("META-INF/jars", "META-INF/jarjar");

    private ConduitUtil() {
    }

    /**
     * Opens the jars of a mod to scan them. The class loader of the context has to be closed afterwards.
     *
     * @param hydraulic the Hydraulic instance
     * @param mod the mod, which has to have a jar on disk
     * @return the context to scan with
     */
    @NotNull
    public static ConduitContext open(@NotNull HydraulicImpl hydraulic, @NotNull ModInfo mod) {
        Collection<Path> origin = mod.origin();
        ConduitContext conduit = ConduitContext.load(origin.toArray(Path[]::new));

        // A JiJ'd mod reports the jar it is nested inside, so its own classes are in a nested jar.
        for (Path jar : origin) {
            if (Files.isRegularFile(jar)) {
                NESTED_JARS.forEach(directory -> conduit.addNestedJars(jar, directory));
            }
        }

        // Other mods' jars are resolved against but never scanned, as registrations are often routed through a library.
        for (Path jar : hydraulic.modJars()) {
            if (!origin.contains(jar)) {
                conduit.addContextJar(jar);
            }
        }

        return conduit;
    }
}
