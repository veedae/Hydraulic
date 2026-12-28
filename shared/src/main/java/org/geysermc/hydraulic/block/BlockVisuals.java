package org.geysermc.hydraulic.block;

import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.NotNull;

import java.util.Set;

/**
 * How every state of a block looks.
 *
 * @param states the visual of each state
 * @param boneProperties the properties that are used to show and hide bones of the geometry
 */
public record BlockVisuals(
        @NotNull StateValues<BlockVisual> states,
        @NotNull Set<Property<?>> boneProperties
) {
}
