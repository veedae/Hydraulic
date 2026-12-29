package org.geysermc.hydraulic.block;

import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.blockstate.BlockState;
import team.unnamed.creative.blockstate.Condition;
import team.unnamed.creative.blockstate.MultiVariant;
import team.unnamed.creative.blockstate.Selector;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * A blockstate file, which decides the models that are drawn for each state of a block.
 */
public final class StateDefinition {
    // Property values -> variant
    private final Map<Map<String, String>, MultiVariant> variants = new LinkedHashMap<>();
    private final List<Selector> multipart;

    public StateDefinition(@NotNull BlockState state) {
        state.variants().forEach((key, variant) -> this.variants.put(parseProperties(key), variant));
        this.multipart = state.multipart();
    }

    /**
     * Checks if the model is rotated in any state of the block.
     *
     * @return whether there is a variant with a rotation
     */
    public boolean hasRotations() {
        return Stream.concat(this.variants.values().stream(), this.multipart.stream().map(Selector::variant))
                .flatMap(variant -> variant.variants().stream())
                .anyMatch(variant -> !ModelRotation.of(variant).equals(ModelRotation.NONE));
    }

    /**
     * Gets what is drawn for a state of the block. This is a single variant, unless it is made out of multiple parts.
     *
     * @param state the state
     * @return the variants to draw, which is empty if the blockstate file doesn't cover the state
     */
    @NotNull
    public List<MultiVariant> variants(@NotNull net.minecraft.world.level.block.state.BlockState state) {
        Map<String, String> properties = new HashMap<>();
        for (Property<?> property : state.getProperties()) {
            properties.put(property.getName(), valueName(property, state));
        }

        return variants(properties);
    }

    /**
     * Gets what is drawn for a state of the block.
     *
     * @param properties the value of each property
     * @return the variants to draw, which is empty if the blockstate file doesn't cover the state
     * @see #variants(net.minecraft.world.level.block.state.BlockState)
     */
    @NotNull
    public List<MultiVariant> variants(@NotNull Map<String, String> properties) {
        for (Map.Entry<Map<String, String>, MultiVariant> variant : this.variants.entrySet()) {
            if (properties.entrySet().containsAll(variant.getKey().entrySet())) {
                return List.of(variant.getValue());
            }
        }

        return this.multipart.stream()
                .filter(selector -> matches(selector.condition(), properties))
                .map(Selector::variant)
                .toList();
    }

    private static Map<String, String> parseProperties(@NotNull String key) {
        Map<String, String> properties = new HashMap<>();
        for (String property : key.split(",")) {
            int separator = property.indexOf('=');
            if (separator != -1) {
                properties.put(property.substring(0, separator), property.substring(separator + 1));
            }
        }

        return properties;
    }

    private static boolean matches(@NotNull Condition condition, @NotNull Map<String, String> properties) {
        return switch (condition) {
            case Condition.And and -> and.conditions().stream().allMatch(child -> matches(child, properties));
            case Condition.Or or -> or.conditions().stream().anyMatch(child -> matches(child, properties));
            case Condition.Match match -> matches(match.value().toString(), properties.get(match.key()));
            default -> true;
        };
    }

    /**
     * Checks a value against the values in a condition, e.g. {@code low|tall} or {@code !none}.
     */
    private static boolean matches(@NotNull String expected, @Nullable String value) {
        return value != null && Arrays.stream(expected.split("\\|"))
                .anyMatch(term -> term.startsWith("!") ? !term.substring(1).equals(value) : term.equals(value));
    }

    private static <T extends Comparable<T>> String valueName(@NotNull Property<T> property, @NotNull net.minecraft.world.level.block.state.BlockState state) {
        return property.getName(state.getValue(property));
    }
}
