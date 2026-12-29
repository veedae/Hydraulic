package org.geysermc.hydraulic.pack;

import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.jetbrains.annotations.NotNull;
import team.unnamed.creative.ResourcePack;

/**
 * Recreates assets that a mod makes in its client code, so they aren't in its jar.
 * <p>
 * Implementations are found using a {@link java.util.ServiceLoader}.
 */
public interface AssetGenerator {
    /**
     * Generates the assets of a mod. This is called for every mod, before any of them are converted.
     *
     * @param mod the mod
     * @param assets the assets that are in the jars of all mods and vanilla
     * @param pack the pack to add the generated assets to, which are used instead of ones with the same name
     */
    void generate(@NotNull ModInfo mod, @NotNull ModAssets assets, @NotNull ResourcePack pack);
}
