package org.geysermc.hydraulic.block;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The texture in a slot of a block's geometry.
 *
 * @param id the id of the texture in the terrain atlas
 * @param tintMethod the Bedrock tint method, or null if the texture isn't tinted
 * @param shaded whether faces get darker depending on the direction they face
 * @param ambientOcclusion whether the texture gets darker around neighbouring blocks
 * @param variation whether the id is for texture variations, see {@link TextureVariations}
 */
public record BlockTexture(
        @NotNull String id,
        @Nullable String tintMethod,
        boolean shaded,
        boolean ambientOcclusion,
        boolean variation
) {
}
