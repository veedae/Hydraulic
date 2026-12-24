package org.geysermc.hydraulic.block;

import net.minecraft.world.level.block.state.BlockState;
import org.geysermc.geyser.api.block.custom.CustomBlockPermutation;
import org.geysermc.geyser.api.block.custom.component.CustomBlockComponents;
import org.geysermc.geyser.api.block.custom.component.GeometryComponent;
import org.geysermc.geyser.api.block.custom.component.MaterialInstance;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Creates the permutations of a block, which have the components that depend on its state.
 * <p>
 * Bedrock adds up the components of the block and of every permutation whose condition is met. Each component gets its own
 * permutations, so it only needs one for the states that matter to it and are different from the block. The definitions of
 * many mods don't fit in a packet otherwise.
 */
final class Permutations {
    private final VisibleProperties visible;
    private final Map<BlockState, CustomBlockComponents> states;
    private final CustomBlockComponents base;
    private final Map<String, CustomBlockComponents.Builder> permutations = new LinkedHashMap<>();

    private Permutations(VisibleProperties visible, Map<BlockState, CustomBlockComponents> states, CustomBlockComponents base) {
        this.visible = visible;
        this.states = states;
        this.base = base;
    }

    /**
     * Creates the permutations of a block.
     *
     * @param visible the properties of the block
     * @param states the components of each state, which don't need to have the ones that are the same as the block's
     * @param base the components of the block
     * @return the permutations
     */
    @NotNull
    static List<CustomBlockPermutation> of(@NotNull VisibleProperties visible, @NotNull Map<BlockState, CustomBlockComponents> states, @NotNull CustomBlockComponents base) {
        Permutations permutations = new Permutations(visible, states, base);
        permutations.add(CustomBlockComponents::geometry, Permutations::look, CustomBlockComponents.Builder::geometry);
        permutations.add(CustomBlockComponents::materialInstances, Permutations::look, (builder, materials) -> materials.forEach(builder::materialInstance));
        permutations.add(CustomBlockComponents::transformation, value -> value, CustomBlockComponents.Builder::transformation);
        permutations.add(CustomBlockComponents::selectionBox, value -> value, CustomBlockComponents.Builder::selectionBox);
        permutations.add(CustomBlockComponents::collisionBoxes, value -> value, CustomBlockComponents.Builder::collisionBoxes);
        permutations.add(CustomBlockComponents::lightEmission, value -> value, CustomBlockComponents.Builder::lightEmission);
        return permutations.permutations.entrySet().stream()
                .map(entry -> new CustomBlockPermutation(entry.getValue().build(), entry.getKey()))
                .toList();
    }

    /**
     * Adds the permutations for one of the components.
     *
     * @param component gets the component
     * @param look gets what can be compared to see if components are the same
     * @param setter sets the component
     */
    private <T> void add(Function<CustomBlockComponents, T> component, Function<T, Object> look, BiConsumer<CustomBlockComponents.Builder, T> setter) {
        Map<Object, T> components = new HashMap<>();
        Object baseLook = look.apply(component.apply(this.base));
        this.visible.conditions(state -> {
            T value = this.states.containsKey(state) ? component.apply(this.states.get(state)) : null;
            if (value == null) {
                return baseLook;
            }
            components.put(look.apply(value), value);
            return look.apply(value);
        }).forEach((condition, value) -> {
            if (value != null && !value.equals(baseLook)) {
                setter.accept(this.permutations.computeIfAbsent(condition, key -> CustomBlockComponents.builder()), components.get(value));
            }
        });
    }

    // Geyser's components can't be compared
    @Nullable
    private static Object look(@Nullable GeometryComponent geometry) {
        return geometry == null ? null : Arrays.asList(geometry.identifier(), geometry.culling(), geometry.boneVisibility());
    }

    private static Object look(Map<String, MaterialInstance> materials) {
        Map<String, Object> looks = new HashMap<>();
        materials.forEach((name, material) -> looks.put(name, Arrays.asList(
                material.texture(), material.renderMethod(), material.tintMethod(), material.ambientOcclusionExponent(), material.textureVariation()
        )));
        return looks;
    }
}
