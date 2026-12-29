package org.geysermc.hydraulic.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * A value for every state of a block, narrowed down to the properties that change it.
 * <p>
 * Every combination of a block's properties is sent to Bedrock clients, and many make no difference to them
 * (e.g. how far leaves are from a log). Large modpacks have too many states to send unless those are left out.
 *
 * @param <T> the type of the value
 */
public final class StateValues<T> {
    private final BlockState defaultState;
    private final Map<BlockState, T> values;
    private final List<Property<?>> properties;
    // One state for every combination of the properties that change the value
    private final List<BlockState> distinctStates;

    private StateValues(@NotNull BlockState defaultState, @NotNull Map<BlockState, T> values) {
        this.defaultState = defaultState;
        this.values = values;
        this.properties = defaultState.getProperties().stream().filter(this::changesValue).toList();
        this.distinctStates = defaultState.getBlock().getStateDefinition().getPossibleStates().stream()
                .filter(state -> reduce(state, this.properties) == state)
                .toList();
    }

    /**
     * Works out the value for every state of a block.
     *
     * @param block the block
     * @param value gets the value for a state
     * @return the values
     * @param <T> the type of the value
     */
    @NotNull
    public static <T> StateValues<T> of(@NotNull Block block, @NotNull Function<BlockState, T> value) {
        Map<BlockState, T> values = new LinkedHashMap<>();
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            values.put(state, value.apply(state));
        }

        return new StateValues<>(block.defaultBlockState(), values);
    }

    /**
     * Gets a value that is derived from this one.
     *
     * @param mapper gets the derived value
     * @return the derived values
     * @param <R> the type of the derived value
     */
    @NotNull
    public <R> StateValues<R> map(@NotNull Function<T, R> mapper) {
        return of(this.defaultState.getBlock(), state -> mapper.apply(get(state)));
    }

    public T get(@NotNull BlockState state) {
        return this.values.get(state);
    }

    public T defaultValue() {
        return get(this.defaultState);
    }

    @NotNull
    public Collection<T> values() {
        return this.values.values();
    }

    /**
     * Gets the properties that change the value.
     *
     * @return the properties
     */
    @NotNull
    public List<Property<?>> properties() {
        return this.properties;
    }

    /**
     * Gets every value that isn't the default state's.
     *
     * @return the values, by the Molang condition for the states that have them. The same value can have multiple conditions
     */
    @NotNull
    public Map<String, T> overrides() {
        Map<String, T> overrides = new LinkedHashMap<>();
        for (StateGroup<T> group : groups()) {
            if (!group.value().equals(defaultValue())) {
                overrides.put(group.condition(), group.value());
            }
        }

        return overrides;
    }

    /**
     * Gets the Molang condition for the states that have the given value.
     *
     * @param value the value
     * @return the condition, or null if every state has the value
     */
    @Nullable
    public String conditionFor(@NotNull T value) {
        if (this.properties.isEmpty()) {
            return null;
        }

        List<String> matching = new ArrayList<>();
        List<String> others = new ArrayList<>();
        for (StateGroup<T> group : groups()) {
            (group.value().equals(value) ? matching : others).add("(" + group.condition() + ")");
        }

        // Use whichever is shorter
        return others.size() < matching.size() ? "!(" + String.join(" || ", others) + ")" : String.join(" || ", matching);
    }

    /**
     * Combines the states that have the same value into groups with a simple condition. The client is sent every
     * condition and checks it for every state, which is a lot for blocks like walls otherwise.
     */
    private List<StateGroup<T>> groups() {
        List<StateGroup<T>> groups = this.distinctStates.stream().map(state -> StateGroup.of(state, this.properties, get(state))).toList();
        int count;
        do {
            count = groups.size();
            for (Property<?> property : this.properties) {
                groups = merge(groups, property);
            }
        } while (groups.size() < count);

        return groups;
    }

    /**
     * Merges groups where nothing but the values of the given property is different.
     */
    private static <T> List<StateGroup<T>> merge(List<StateGroup<T>> groups, Property<?> property) {
        Map<StateGroup<T>, Set<Comparable<?>>> merged = new LinkedHashMap<>();
        for (StateGroup<T> group : groups) {
            merged.computeIfAbsent(group.with(property, Set.of()), key -> new HashSet<>()).addAll(group.properties().get(property));
        }

        return merged.entrySet().stream().map(entry -> entry.getKey().with(property, entry.getValue())).toList();
    }

    /**
     * Copies the properties that matter onto the default state, so states that look the same become the same state.
     *
     * @param state the state
     * @param properties the properties to keep
     * @return the state with every other property at its default value
     */
    @NotNull
    public static BlockState reduce(@NotNull BlockState state, @NotNull Collection<Property<?>> properties) {
        BlockState reduced = state.getBlock().defaultBlockState();
        for (Property<?> property : properties) {
            reduced = copy(property, state, reduced);
        }

        return reduced;
    }

    private boolean changesValue(Property<?> property) {
        return this.values.entrySet().stream()
                .anyMatch(entry -> !entry.getValue().equals(get(copy(property, this.defaultState, entry.getKey()))));
    }

    private static <V extends Comparable<V>> BlockState copy(Property<V> property, BlockState from, BlockState to) {
        return to.setValue(property, from.getValue(property));
    }

    /**
     * States that have the same value.
     *
     * @param properties the values each property can have in these states. They have every combination of those
     * @param value the value
     */
    private record StateGroup<T>(@NotNull Map<Property<?>, Set<Comparable<?>>> properties, @NotNull T value) {
        private static <T> StateGroup<T> of(BlockState state, List<Property<?>> properties, T value) {
            Map<Property<?>, Set<Comparable<?>>> values = new LinkedHashMap<>();
            properties.forEach(property -> values.put(property, Set.of(state.getValue(property))));
            return new StateGroup<>(values, value);
        }

        private StateGroup<T> with(Property<?> property, Set<Comparable<?>> values) {
            Map<Property<?>, Set<Comparable<?>>> properties = new LinkedHashMap<>(this.properties);
            properties.put(property, values);
            return new StateGroup<>(properties, this.value);
        }

        private String condition() {
            return this.properties.entrySet().stream()
                    .filter(entry -> entry.getValue().size() < entry.getKey().getPossibleValues().size())
                    .map(entry -> BlockProperties.condition(entry.getKey(), entry.getValue()))
                    .collect(Collectors.joining(" && "));
        }
    }
}
