package org.geysermc.hydraulic.block;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.blockstate.Condition;

import java.util.Arrays;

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
