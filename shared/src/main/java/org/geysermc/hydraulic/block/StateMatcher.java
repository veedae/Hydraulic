package org.geysermc.hydraulic.block;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.blockstate.Condition;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Checks which parts of a blockstate file apply to a block state.
 */
public final class StateMatcher {
    private StateMatcher() {
    }

    /**
     * Checks the key of a variant, such as {@code facing=north,lit=true}.
     *
     * @param state the block state
     * @param variant the key of the variant
     * @return whether every property in the key has that value
     */
    public static boolean matches(@NotNull BlockState state, @NotNull String variant) {
        return Arrays.stream(variant.split(",")).allMatch(property -> {
            String[] keyAndValue = property.split("=", 2);
            return keyAndValue.length == 2 && keyAndValue[1].equals(value(state, keyAndValue[0]));
        });
    }

    /**
     * Gets the key of the variant that only has one state.
     *
     * @param state the block state
     * @return the key, with every property of the state
     */
    @NotNull
    public static String variant(@NotNull BlockState state) {
        return state.getProperties().stream()
                .map(property -> property.getName() + "=" + value(state, property))
                .collect(Collectors.joining(","));
    }

    /**
     * Checks the condition of a multipart part.
     *
     * @param state the block state
     * @param condition the condition
     * @return whether the part is shown
     */
    public static boolean matches(@NotNull BlockState state, @NotNull Condition condition) {
        return switch (condition) {
            case Condition.And and -> and.conditions().stream().allMatch(part -> matches(state, part));
            case Condition.Or or -> or.conditions().stream().anyMatch(part -> matches(state, part));
            case Condition.Match match -> matchesValue(value(state, match.key()), match.value().toString());
            default -> condition == Condition.NONE;
        };
    }

    /**
     * Checks conditions that all have to be met, written the way they are in a multipart part.
     *
     * @param state the block state
     * @param conditions the accepted values of each property
     * @return whether every property has an accepted value
     */
    public static boolean matches(@NotNull BlockState state, @NotNull Map<String, String> conditions) {
        return conditions.entrySet().stream().allMatch(condition -> matchesValue(value(state, condition.getKey()), condition.getValue()));
    }

    /**
     * Gets the value of a property the way it's written in blockstate files.
     *
     * @param state the block state
     * @param property the property
     * @return the name of the value
     */
    @NotNull
    public static <T extends Comparable<T>> String value(@NotNull BlockState state, @NotNull Property<T> property) {
        return property.getName(state.getValue(property));
    }

    @Nullable
    private static String value(BlockState state, String name) {
        Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
        return property == null ? null : value(state, property);
    }

    // Accepts any of the values in "north|south", or all but these in "!north|south"
    private static boolean matchesValue(@Nullable String value, String expected) {
        boolean inverted = expected.startsWith("!");
        String[] values = expected.substring(inverted ? 1 : 0).split("\\|");
        return value != null && Arrays.asList(values).contains(value) != inverted;
    }
}
