package org.geysermc.hydraulic.block;

import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VisiblePropertiesTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void keepsOnlyTheDefaultStateWhenEveryStateLooksTheSame() {
        VisibleProperties visible = VisibleProperties.of(Blocks.OAK_LEAVES, state -> "leaves");

        assertEquals(List.of(), visible.properties());
        assertEquals(List.of(Blocks.OAK_LEAVES.defaultBlockState()), visible.states());
    }

    @Test
    void keepsPropertiesThatChangeTheLook() {
        VisibleProperties visible = VisibleProperties.of(Blocks.FURNACE, state -> state.getValue(AbstractFurnaceBlock.LIT));

        assertEquals(List.of(AbstractFurnaceBlock.LIT), visible.properties());
        assertEquals(2, visible.states().size());
    }

    @Test
    void keepsPropertiesThatOnlyMatterTogether() {
        VisibleProperties visible = VisibleProperties.of(Blocks.OAK_LEAVES, VisiblePropertiesTest::isWetAndPlaced);

        assertEquals(2, visible.properties().size());
        assertEquals(4, visible.states().size());
    }

    @Test
    void conditionsOnlyHaveWhatMatters() {
        VisibleProperties visible = VisibleProperties.of(Blocks.FURNACE, state -> state);

        assertEquals(Map.of(
                "query.block_property('lit') == true", 13,
                "query.block_property('lit') == false", 0
        ), visible.conditions(BlockState::getLightEmission));
        assertEquals(Map.of("1", "furnace"), visible.conditions(state -> "furnace"));
    }

    @Test
    void conditionsJoinValuesThatAreTheSame() {
        VisibleProperties visible = VisibleProperties.of(Blocks.FURNACE, state -> state);

        assertEquals(Map.of(
                "(query.block_property('facing') == 'north' || query.block_property('facing') == 'south')", Direction.Axis.Z,
                "(query.block_property('facing') == 'west' || query.block_property('facing') == 'east')", Direction.Axis.X
        ), visible.conditions(state -> state.getValue(AbstractFurnaceBlock.FACING).getAxis()));
    }

    @Test
    void conditionIsNeverMetWithoutStates() {
        VisibleProperties visible = VisibleProperties.of(Blocks.FURNACE, state -> state);
        assertEquals("0", visible.condition(state -> false));
        assertEquals("query.block_property('lit') == true", visible.condition(state -> state.getValue(AbstractFurnaceBlock.LIT)));
    }

    private static boolean isWetAndPlaced(BlockState state) {
        return state.getValue(LeavesBlock.WATERLOGGED) && state.getValue(LeavesBlock.PERSISTENT);
    }
}
