package org.geysermc.hydraulic.renderer;

import net.kyori.adventure.key.Key;
import org.jetbrains.annotations.NotNull;

/**
 * What a fluid is shown with.
 *
 * @param still the texture of the top and bottom
 * @param flowing the texture of the sides
 * @param tint the colour to multiply the textures by
 */
public record FluidTextures(@NotNull Key still, @NotNull Key flowing, int tint) {
}
