package org.geysermc.hydraulic.block;

import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BlockItemsTest {
    private static final Vec3 NORTH_WEST = new Vec3(0.25, 0.5, 0);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void turnsPlacesWithTheBlock() {
        assertTurned(new Vec3(0.25, 0.5, 0), Direction.NORTH);
        assertTurned(new Vec3(1, 0.5, 0.25), Direction.EAST);
        assertTurned(new Vec3(0.75, 0.5, 1), Direction.SOUTH);
        assertTurned(new Vec3(0, 0.5, 0.75), Direction.WEST);
    }

    @Test
    void keepsPlacesInBlocksThatDoNotTurn() {
        assertEquals(NORTH_WEST, BlockItems.turn(NORTH_WEST, Blocks.STONE.defaultBlockState()));
    }

    @Test
    void fitsPlacesInTheShapeOfTheBlock() {
        Vec3 frontOfASlab = BlockItems.inside(Block.box(0, 0, 8, 16, 16, 16), new Vec3(0.75, 0.5, 0));

        assertEquals(new Vec3(0.75, 0.5, 0.5), frontOfASlab);
        assertEquals(NORTH_WEST, BlockItems.inside(Shapes.empty(), NORTH_WEST));
    }

    private static void assertTurned(Vec3 expected, Direction facing) {
        BlockState furnace = Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        assertEquals(0, expected.distanceTo(BlockItems.turn(NORTH_WEST, furnace)), 1.0E-4, () -> facing + " is wrong");
    }
}
