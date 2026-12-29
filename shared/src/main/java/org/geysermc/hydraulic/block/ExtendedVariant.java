package org.geysermc.hydraulic.block;

/**
 * The parts of a variant in a blockstate file that creative doesn't read.
 * This is implemented by every {@link team.unnamed.creative.blockstate.Variant} using a mixin.
 */
public interface ExtendedVariant {
    /**
     * Gets the rotation on the Z axis, which is applied after the other ones.
     *
     * @return the rotation in degrees
     */
    int hydraulic$z();

    /**
     * Checks if a mod added the type of this variant, so its code decides what is drawn. The model may not exist then.
     *
     * @return whether the type is from a mod
     */
    boolean hydraulic$isCustom();

    void hydraulic$extend(int z, boolean custom);
}
