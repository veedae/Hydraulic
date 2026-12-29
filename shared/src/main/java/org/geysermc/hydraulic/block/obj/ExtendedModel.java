package org.geysermc.hydraulic.block.obj;

import org.jetbrains.annotations.Nullable;

/**
 * The parts of a model that creative doesn't read.
 * This is implemented by every {@link team.unnamed.creative.model.Model} using a mixin.
 */
public interface ExtendedModel {
    /**
     * Gets the OBJ file with the shape of the model.
     *
     * @return the reference to the file, or null if the model doesn't use one
     */
    @Nullable
    ObjReference hydraulic$obj();

    void hydraulic$setObj(@Nullable ObjReference obj);
}
