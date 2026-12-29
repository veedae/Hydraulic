package org.geysermc.hydraulic.block;

import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModelRotationTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void pillarsLieAlongTheirAxis() {
        assertRotation(0, 0, axis(Direction.Axis.Y));
        assertRotation(90, 90, axis(Direction.Axis.X));
        assertRotation(90, 0, axis(Direction.Axis.Z));
    }

    @Test
    void blocksThatFaceAnyDirectionAreUprightWhenFacingUp() {
        BlockState rod = Blocks.END_ROD.defaultBlockState();
        assertRotation(0, 0, rod.setValue(BlockStateProperties.FACING, Direction.UP));
        assertRotation(180, 0, rod.setValue(BlockStateProperties.FACING, Direction.DOWN));
        assertRotation(90, 0, rod.setValue(BlockStateProperties.FACING, Direction.NORTH));
        assertRotation(90, 90, rod.setValue(BlockStateProperties.FACING, Direction.EAST));
    }

    @Test
    void horizontalBlocksFaceNorthWithoutRotation() {
        BlockState furnace = Blocks.FURNACE.defaultBlockState();
        assertRotation(0, 0, furnace.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        assertRotation(0, 270, furnace.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
    }

    @Test
    void attachedBlocksAreTurnedOntoTheirSurface() {
        BlockState lever = Blocks.LEVER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
        assertRotation(0, 90, lever.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR));
        assertRotation(90, 90, lever.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.WALL));
        assertRotation(180, 90, lever.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.CEILING));
    }

    @Test
    void otherBlocksAreNotRotated() {
        assertRotation(0, 0, Blocks.STONE.defaultBlockState());
    }

    private static BlockState axis(Direction.Axis axis) {
        Block log = Blocks.OAK_LOG;
        return log.defaultBlockState().setValue(BlockStateProperties.AXIS, axis);
    }

    private static void assertRotation(int x, int y, BlockState state) {
        assertEquals(new ModelRotation(x, y, 0, false), ModelRotation.of(state));
    }
}
