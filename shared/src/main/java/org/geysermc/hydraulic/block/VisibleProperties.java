package org.geysermc.hydraulic.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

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
    private static final String STATE_CONDITION = "query.block_property('%s') == %s";
    private static final String ALWAYS = "1";
    private static final String NEVER = "0";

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

    /**
     * Finds out in which states something has which value.
     * <p>
     * Properties that don't matter for it aren't in the conditions, which keeps the number of conditions low.
     *
     * @param value gets the value for one of the {@link #states()}
     * @return the values by their Molang condition. Only one of the conditions is met in each state
     * @param <T> the type of the value
     */
    @NotNull
    <T> Map<String, T> conditions(@NotNull Function<BlockState, T> value) {
        Map<BlockState, T> values = new HashMap<>();
        this.states.forEach(state -> values.put(state, value.apply(state)));

        // Values of a property that make no difference are handled as the first one of them
        Map<Property<?>, Map<String, List<String>>> sameValues = new LinkedHashMap<>();
        for (Property<?> property : this.properties) {
            sameValues.put(property, this.sameValues(property, values));
        }

        Map<String, T> conditions = new LinkedHashMap<>();
        for (BlockState state : this.states) {
            if (sameValues.entrySet().stream().allMatch(entry -> entry.getValue().containsKey(StateMatcher.value(state, entry.getKey())))) {
                String condition = sameValues.entrySet().stream()
                        .filter(entry -> entry.getValue().size() > 1)
                        .map(entry -> condition(entry.getKey(), entry.getValue().get(StateMatcher.value(state, entry.getKey()))))
                        .collect(Collectors.joining(" && "));
                conditions.put(condition.isEmpty() ? ALWAYS : condition, values.get(state));
            }
        }
        return conditions;
    }

    /**
     * Gets the Molang condition for something that is only there in some states.
     *
     * @param present whether it's there in one of the {@link #states()}
     * @return the condition
     */
    @NotNull
    String condition(@NotNull Predicate<BlockState> present) {
        return this.conditions(present::test).entrySet().stream()
                .filter(Map.Entry::getValue)
                .map(Map.Entry::getKey)
                .reduce((a, b) -> a + " || " + b).orElse(NEVER);
    }

    /**
     * Groups the values of a property that can replace each other in every state.
     *
     * @return the values in each group, by the first one of them
     */
    private <V extends Comparable<V>, T> Map<String, List<String>> sameValues(Property<V> property, Map<BlockState, T> values) {
        Map<String, List<String>> groups = new LinkedHashMap<>();
        List<V> first = new ArrayList<>();
        for (V value : property.getPossibleValues()) {
            V same = first.stream()
                    .filter(other -> this.states.stream()
                            .filter(state -> state.getValue(property).equals(value))
                            .allMatch(state -> Objects.equals(values.get(state), values.get(state.setValue(property, other)))))
                    .findFirst().orElse(value);
            if (same == value) {
                first.add(value);
            }
            groups.computeIfAbsent(property.getName(same), name -> new ArrayList<>()).add(property.getName(value));
        }
        return groups;
    }

    private static String condition(Property<?> property, List<String> values) {
        boolean text = property.getValueClass() != Integer.class && property.getValueClass() != Boolean.class;
        String condition = values.stream()
                .map(value -> String.format(STATE_CONDITION, property.getName(), text ? "'" + value + "'" : value))
                .collect(Collectors.joining(" || "));
        return values.size() > 1 ? "(" + condition + ")" : condition;
    }

    @NotNull
    private static <T extends Comparable<T>> BlockState copy(@NotNull Property<T> property, @NotNull BlockState from, @NotNull BlockState to) {
        return to.setValue(property, from.getValue(property));
    }
}
