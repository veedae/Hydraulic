package org.geysermc.hydraulic.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The properties of a block that change how it looks.
 * <p>
 * Every other property, such as the distance of leaves to the nearest log, multiplies the states of the Bedrock block for
 * nothing. Mods add so many of them that the server and the players' devices can run out of memory.
 *
 * @param properties the properties that change how the block looks
 * @param states one state for each combination of their values
 */
record VisibleProperties(@NotNull List<Property<?>> properties, @NotNull List<BlockState> states) {
    /**
     * Finds the visible properties of a block.
     *
     * @param block the block
     * @param look gets what a state looks like, which is equal for states that look the same
     * @return the visible properties
     */
    @NotNull
    static VisibleProperties of(@NotNull Block block, @NotNull Function<BlockState, Object> look) {
        Map<BlockState, Object> looks = new HashMap<>();
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            looks.put(state, look.apply(state));
        }

        Collection<Property<?>> all = block.getStateDefinition().getProperties();
        BlockState defaultState = block.defaultBlockState();
        List<Property<?>> hidden = all.stream()
                .filter(property -> looks.keySet().stream()
                        .allMatch(state -> looks.get(state).equals(looks.get(copy(property, defaultState, state)))))
                .toList();
        return new VisibleProperties(
                all.stream().filter(property -> !hidden.contains(property)).toList(),
                block.getStateDefinition().getPossibleStates().stream()
                        .filter(state -> hidden.stream().allMatch(property -> state.getValue(property).equals(defaultState.getValue(property))))
                        .toList()
        );
    }

    @NotNull
    private static <T extends Comparable<T>> BlockState copy(@NotNull Property<T> property, @NotNull BlockState from, @NotNull BlockState to) {
        return to.setValue(property, from.getValue(property));
    }
}
