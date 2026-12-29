package org.geysermc.hydraulic.block;

import net.kyori.adventure.key.Key;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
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
     * Gets the rotation that blocks usually have for the direction they are in. Those that can go up or down
     * have an upright model, and others one that faces north.
     *
     * @param state the state of the block
     * @return the rotation
     */
    @NotNull
    public static ModelRotation of(@NotNull BlockState state) {
        if (state.hasProperty(BlockStateProperties.AXIS)) {
            return switch (state.getValue(BlockStateProperties.AXIS)) {
                case X -> new ModelRotation(90, 90, 0, false);
                case Y -> NONE;
                case Z -> new ModelRotation(90, 0, 0, false);
            };
        }

        if (state.hasProperty(BlockStateProperties.FACING)) {
            Direction facing = state.getValue(BlockStateProperties.FACING);
            return switch (facing) {
                case UP -> NONE;
                case DOWN -> new ModelRotation(180, 0, 0, false);
                default -> new ModelRotation(90, fromNorth(facing), 0, false);
            };
        }

        int y = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? fromNorth(state.getValue(BlockStateProperties.HORIZONTAL_FACING)) : 0;
        if (state.hasProperty(BlockStateProperties.ATTACH_FACE)) {
            return switch (state.getValue(BlockStateProperties.ATTACH_FACE)) {
                case FLOOR -> new ModelRotation(0, y, 0, false);
                case WALL -> new ModelRotation(90, y, 0, false);
                case CEILING -> new ModelRotation(180, y, 0, false);
            };
        }
        return new ModelRotation(0, y, 0, false);
    }

    /**
     * Gets the rotation that the models of doors usually have, which face east.
     *
     * @param state the state of the door
     * @return the rotation
     */
    @NotNull
    public static ModelRotation ofDoor(@NotNull BlockState state) {
        int y = fromNorth(state.getValue(DoorBlock.FACING)) - 90;
        if (state.getValue(DoorBlock.OPEN)) {
            y += state.getValue(DoorBlock.HINGE) == DoorHingeSide.LEFT ? 90 : -90;
        }
        return new ModelRotation(0, Math.floorMod(y, 360), 0, false);
    }

    private static int fromNorth(Direction direction) {
        return ((int) direction.toYRot() + 180) % 360;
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
