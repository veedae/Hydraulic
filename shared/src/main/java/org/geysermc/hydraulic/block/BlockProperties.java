package org.geysermc.hydraulic.block;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import org.geysermc.geyser.api.block.custom.CustomBlockData;
import org.geysermc.geyser.api.block.custom.CustomBlockState;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Converts Java block properties to Bedrock.
 * <p>
 * Bedrock uses the first value of each property for the default state, which is also what the item icon shows. It always
 * puts {@code false} first for booleans, so they are numbers instead to be able to put the default value on Java first.
 */
public final class BlockProperties {
    /**
     * Adds a property to a block.
     *
     * @param builder the block
     * @param property the property
     * @param defaultState the default state of the block
     */
    public static <T extends Comparable<T>> void add(@NotNull CustomBlockData.Builder builder, @NotNull Property<T> property, @NotNull BlockState defaultState) {
        List<T> values = new ArrayList<>(property.getPossibleValues());
        values.remove(defaultState.getValue(property));
        values.addFirst(defaultState.getValue(property));

        if (isNumber(property)) {
            builder.intProperty(property.getName(), values.stream().map(BlockProperties::number).toList());
        } else {
            builder.stringProperty(property.getName(), values.stream().map(property::getName).toList());
        }
    }

    /**
     * Copies the value of a property to a Bedrock state.
     *
     * @param builder the Bedrock state
     * @param property the property
     * @param state the state to get the value from
     */
    public static <T extends Comparable<T>> void set(@NotNull CustomBlockState.Builder builder, @NotNull Property<T> property, @NotNull BlockState state) {
        T value = state.getValue(property);
        if (isNumber(property)) {
            builder.intProperty(property.getName(), number(value));
        } else {
            builder.stringProperty(property.getName(), property.getName(value));
        }
    }

    /**
     * Gets the Molang condition for a property having the same value as in the given state.
     *
     * @param property the property
     * @param state the state to get the value from
     * @return the condition
     */
    @NotNull
    public static <T extends Comparable<T>> String condition(@NotNull Property<T> property, @NotNull BlockState state) {
        T value = state.getValue(property);
        return "query.block_property('%s') == %s".formatted(property.getName(), isNumber(property) ? number(value) : "'" + property.getName(value) + "'");
    }

    private static boolean isNumber(Property<?> property) {
        return property instanceof IntegerProperty || property instanceof BooleanProperty;
    }

    private static int number(Object value) {
        return value instanceof Boolean bool ? (bool ? 1 : 0) : (Integer) value;
    }
}
