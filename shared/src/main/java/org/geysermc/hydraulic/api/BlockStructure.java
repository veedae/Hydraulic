package org.geysermc.hydraulic.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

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
}
