package org.geysermc.hydraulic.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * An entity that is made of blocks, such as an elevator or a ship. Bedrock can't run the code that draws it, so
 * Hydraulic shows its blocks one by one.
 *
 * <p>Mods can implement this on their entity.</p>
 */
public interface BlockStructure {
    /**
     * Gets the blocks of the structure. This is called every second.
     *
     * @return the blocks by their position in the structure
     */
    @NotNull
    Map<BlockPos, BlockState> structureBlocks();

    /**
     * Gets where a block is in the world. This is called every tick.
     *
     * @param block the position of the block in the structure
     * @return the center of the block
     */
    @NotNull
    Vec3 structurePosition(@NotNull BlockPos block);

    /**
     * Gets whether a block does something when a player uses it, such as a seat or a lever.
     *
     * @param block the position of the block in the structure
     * @return whether Bedrock players should be able to use it
     */
    default boolean isUsable(@NotNull BlockPos block) {
        return false;
    }

    /**
     * Uses a block for a Bedrock player.
     *
     * @param player the player
     * @param hand the hand the player used
     * @param block the position of the block in the structure
     * @return whether the block did something
     */
    default boolean useBlock(@NotNull ServerPlayer player, @NotNull InteractionHand hand, @NotNull BlockPos block) {
        return false;
    }

    /**
     * Gets the block that a passenger of the entity sits on, which has to be a usable one.
     *
     * @param passenger the passenger
     * @return the position of the block in the structure, or {@code null} if the passenger sits on the entity itself
     */
    @Nullable
    default BlockPos seat(@NotNull Entity passenger) {
        return null;
    }
}
