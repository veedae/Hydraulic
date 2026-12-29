package org.geysermc.hydraulic.block;

import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.WallSide;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StateValuesTest {
    private static final List<Property<WallSide>> SIDES = List.of(WallBlock.NORTH, WallBlock.EAST, WallBlock.SOUTH, WallBlock.WEST);
    private static final Pattern COMPARISON = Pattern.compile("query\\.block_property\\('(\\w+)'\\) ([=!]=) '?(\\w+)'?");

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
        StateValues<Boolean> values = StateValues.of(Blocks.OAK_FENCE, state -> state.getValue(FenceBlock.NORTH) && state.getValue(FenceBlock.EAST));
        assertEquals("!((query.block_property('east') == 1 && query.block_property('north') == 1))", values.conditionFor(false));
    }

    @Test
    void combinesStatesWithTheSameValue() {
        // Low and tall sides are the same, and the center covers all of them
        StateValues<String> values = StateValues.of(Blocks.COBBLESTONE_WALL, state ->
                state.getValue(WallBlock.UP) ? "center" : String.valueOf(state.getValue(WallBlock.NORTH) != WallSide.NONE));
        assertEquals(Map.of(
                "query.block_property('north') == 'none' && query.block_property('up') == 0", "false",
                "query.block_property('north') != 'none' && query.block_property('up') == 0", "true"
        ), values.overrides());
    }

    @Test
    void conditionsAreCorrectForEveryState() {
        StateValues<Integer> values = StateValues.of(Blocks.COBBLESTONE_WALL, state ->
                state.getValue(WallBlock.UP) ? 4 : (int) SIDES.stream().filter(property -> state.getValue(property) != WallSide.NONE).count());
        for (BlockState state : Blocks.COBBLESTONE_WALL.getStateDefinition().getPossibleStates()) {
            List<Integer> matching = values.overrides().entrySet().stream()
                    .filter(entry -> matches(entry.getKey(), state))
                    .map(Map.Entry::getValue)
                    .toList();
            assertEquals(values.get(state).equals(values.defaultValue()) ? List.of() : List.of(values.get(state)), matching, state.toString());
        }
    }

    @Test
    void reducesToTheDefaultStateWithoutProperties() {
        BlockState state = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 3).setValue(LeavesBlock.PERSISTENT, true);
        assertEquals(Blocks.OAK_LEAVES.defaultBlockState(), StateValues.reduce(state, List.of()));
        assertEquals(Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), StateValues.reduce(state, List.of(LeavesBlock.PERSISTENT)));
    }

    // Evaluates conditions that only consist of comparisons which all have to be true
    private static boolean matches(String condition, BlockState state) {
        return Arrays.stream(condition.split(" && ")).allMatch(comparison -> {
            Matcher matcher = COMPARISON.matcher(comparison);
            assertTrue(matcher.matches(), comparison);
            Property<?> property = state.getBlock().getStateDefinition().getProperty(matcher.group(1));
            String value = state.getValue(property).toString().replace("true", "1").replace("false", "0");
            return matcher.group(2).equals("==") == value.equals(matcher.group(3));
        });
    }
}
