package org.geysermc.hydraulic.block;

import net.kyori.adventure.key.Key;
import org.jetbrains.annotations.NotNull;
import team.unnamed.creative.blockstate.Variant;

/**
 * How a blockstate file rotates a model. The rotations are applied in the order X, Y and then Z.
 *
 * @param x the X rotation in degrees
 * @param y the Y rotation in degrees
 * @param z the Z rotation in degrees
 * @param uvLock whether the textures stay in place, instead of rotating along with the model
 */
public record ModelRotation(int x, int y, int z, boolean uvLock) {
    public static final ModelRotation NONE = new ModelRotation(0, 0, 0, false);

    /**
     * Gets the rotation of a variant.
     *
     * @param variant the variant
     * @return the rotation
     */
    @NotNull
    public static ModelRotation of(@NotNull Variant variant) {
        return new ModelRotation(variant.x(), variant.y(), variant instanceof ExtendedVariant extended ? extended.hydraulic$z() : 0, variant.uvLock());
    }

    /**
     * Checks if the model has to be rotated itself. Bedrock can only rotate a block along with
     * its textures, and applies the Z rotation before the other ones.
     *
     * @return whether to rotate the model instead of the block
     */
    public boolean needsBaking() {
        return this.uvLock || this.z != 0;
    }

    /**
     * Gets the key for a rotated copy of a model.
     *
     * @param model the key of the model
     * @return the key of the copy
     */
    @NotNull
    public Key appendTo(@NotNull Key model) {
        return Key.key(model.namespace(), model.value() + "_x" + this.x + "_y" + this.y + "_z" + this.z + (this.uvLock ? "_uvlock" : ""));
    }
}
