package org.geysermc.hydraulic.block;

import org.geysermc.hydraulic.util.ImageUtil;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * How a state of a block looks.
 *
 * @param geometry the geometry
 * @param rotX the X rotation of the geometry, in the same direction as Java's blockstate variants
 * @param rotY the Y rotation of the geometry, in the same direction as Java's blockstate variants
 * @param textures the texture for each material instance
 * @param transparency the transparency of the most transparent texture
 */
public record BlockVisual(
        @NotNull BlockGeometry geometry,
        int rotX,
        int rotY,
        @NotNull Map<String, BlockTexture> textures,
        @NotNull ImageUtil.Transparency transparency
) {
    /**
     * Replaces the geometry.
     *
     * @param geometry the new geometry
     * @return the same visual with the new geometry
     */
    @NotNull
    public BlockVisual withGeometry(@NotNull BlockGeometry geometry) {
        return new BlockVisual(geometry, this.rotX, this.rotY, this.textures, this.transparency);
    }
}
