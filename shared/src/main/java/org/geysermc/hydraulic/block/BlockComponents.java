package org.geysermc.hydraulic.block;

import net.minecraft.world.level.block.state.properties.Property;
import org.geysermc.geyser.api.block.custom.CustomBlockPermutation;
import org.geysermc.geyser.api.block.custom.component.CustomBlockComponents;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Collects the Bedrock components of a block. The block has the components of the default state, with
 * permutations for the states where one of them is different.
 */
public final class BlockComponents {
    private final CustomBlockComponents.Builder base = CustomBlockComponents.builder();
    // Molang condition -> components
    private final Map<String, CustomBlockComponents.Builder> permutations = new LinkedHashMap<>();
    private final Set<Property<?>> properties = new HashSet<>();

    /**
     * Adds a component that is the same for every state.
     *
     * @return the builder to add the component to
     */
    @NotNull
    public CustomBlockComponents.Builder base() {
        return this.base;
    }

    /**
     * Adds a component that can be different for each state.
     *
     * @param values the value for each state
     * @param setter sets the component to a value
     * @param <T> the type of the value
     */
    public <T> void add(@NotNull StateValues<T> values, @NotNull BiConsumer<CustomBlockComponents.Builder, T> setter) {
        setter.accept(this.base, values.defaultValue());
        values.overrides().forEach((condition, value) ->
                setter.accept(this.permutations.computeIfAbsent(condition, key -> CustomBlockComponents.builder()), value));
        this.properties.addAll(values.properties());
    }

    /**
     * Keeps properties on Bedrock that aren't used by a permutation.
     *
     * @param properties the properties
     */
    public void addProperties(@NotNull Collection<Property<?>> properties) {
        this.properties.addAll(properties);
    }

    /**
     * Gets the properties Bedrock needs to know about.
     *
     * @return the properties
     */
    @NotNull
    public Set<Property<?>> properties() {
        return this.properties;
    }

    /**
     * Gets the permutations.
     *
     * @return the permutations
     */
    @NotNull
    public List<CustomBlockPermutation> permutations() {
        return this.permutations.entrySet().stream()
                .map(entry -> new CustomBlockPermutation(entry.getValue().build(), entry.getKey()))
                .toList();
    }
}
