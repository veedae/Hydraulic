package org.geysermc.hydraulic.block;

import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class StateValuesTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void sameValueEverywhereNeedsNoProperties() {
        StateValues<Integer> values = StateValues.of(Blocks.OAK_LEAVES, state -> 1);
        assertEquals(List.of(), values.properties());
        assertEquals(Map.of(), values.overrides());
        assertNull(values.conditionFor(1));
    }

    @Test
    void onlyKeepsPropertiesThatChangeTheValue() {
        StateValues<Boolean> values = StateValues.of(Blocks.FURNACE, state -> state.getValue(FurnaceBlock.LIT));
        assertEquals(List.of(FurnaceBlock.LIT), values.properties());
        assertEquals(Map.of("query.block_property('lit') == 1", true), values.overrides());
    }

    @Test
    void overridesEveryStateThatIsNotTheDefault() {
        StateValues<Direction> values = StateValues.of(Blocks.FURNACE, state -> state.getValue(FurnaceBlock.FACING));
        assertEquals(Map.of(
                "query.block_property('facing') == 'east'", Direction.EAST,
                "query.block_property('facing') == 'south'", Direction.SOUTH,
                "query.block_property('facing') == 'west'", Direction.WEST
        ), values.overrides());
    }

    @Test
    void findsPropertiesThatOnlyMatterTogether() {
        StateValues<Boolean> values = StateValues.of(Blocks.OAK_FENCE, state -> state.getValue(FenceBlock.NORTH) && state.getValue(FenceBlock.EAST));
        assertEquals(2, values.properties().size());
        assertEquals("(query.block_property('east') == 1 && query.block_property('north') == 1)", values.conditionFor(true));
    }

    @Test
    void negatesTheConditionIfThatIsShorter() {
        StateValues<Boolean> values = StateValues.of(Blocks.FURNACE, state -> state.getValue(FurnaceBlock.FACING) != Direction.NORTH);
        assertEquals("!((query.block_property('facing') == 'north'))", values.conditionFor(true));
    }

    @Test
    void reducesToTheDefaultStateWithoutProperties() {
        BlockState state = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 3).setValue(LeavesBlock.PERSISTENT, true);
        assertEquals(Blocks.OAK_LEAVES.defaultBlockState(), StateValues.reduce(state, List.of()));
        assertEquals(Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), StateValues.reduce(state, List.of(LeavesBlock.PERSISTENT)));
    }
}
