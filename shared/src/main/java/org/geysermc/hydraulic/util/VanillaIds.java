package org.geysermc.hydraulic.util;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

import java.util.Set;

/**
 * Tells what is from vanilla, and so known to Geyser, apart from what mods add.
 */
public final class VanillaIds {
    // Vanilla registers the arguments of its command library with the name of that
    private static final Set<String> NAMESPACES = Set.of(Identifier.DEFAULT_NAMESPACE, "brigadier");

    private VanillaIds() {
    }

    /**
     * Gets if something is from vanilla.
     *
     * @param id the id of it
     * @return true if it is
     */
    public static boolean isVanilla(@NotNull Identifier id) {
        return NAMESPACES.contains(id.getNamespace());
    }
}
