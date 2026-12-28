package org.geysermc.hydraulic.block;

import org.jetbrains.annotations.NotNull;

/**
 * The texture in a slot of a block's geometry.
 *
 * @param id the id of the texture in the terrain atlas
 * @param tinted whether the texture is tinted
 * @param shaded whether faces get darker depending on the direction they face
 * @param ambientOcclusion whether the texture gets darker around neighbouring blocks
 * @param variation whether the id is for texture variations, see {@link TextureVariations}
 */
public record BlockTexture(
        @NotNull String id,
        boolean tinted,
        boolean shaded,
        boolean ambientOcclusion,
        boolean variation
) {
}
