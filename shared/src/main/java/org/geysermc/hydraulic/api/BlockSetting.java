package org.geysermc.hydraulic.api;

import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * A setting of a block. It is a text if it has neither options nor a range.
 *
 * @param name the name of the setting
 * @param options the names of the values to choose from
 * @param min the lowest value of a number
 * @param max the highest value of a number
 * @param value the value now
 * @param change called with the new value when a player changes it
 */
public record BlockSetting(
        @NotNull Component name,
        @NotNull List<Component> options,
        int min,
        int max,
        @NotNull String value,
        @NotNull Consumer<String> change
) {
    /**
     * Creates a setting that is a number.
     */
    @NotNull
    public static BlockSetting number(@NotNull Component name, int min, int max, int value, @NotNull IntConsumer change) {
        return number(name, List.of(), min, max, value, change);
    }

    /**
     * Creates a setting that is one of some options. Its value is the index of the option.
     */
    @NotNull
    public static BlockSetting choice(@NotNull Component name, @NotNull List<Component> options, int value, @NotNull IntConsumer change) {
        return number(name, options, 0, options.size() - 1, value, change);
    }

    /**
     * Creates a setting that is a text.
     */
    @NotNull
    public static BlockSetting text(@NotNull Component name, @NotNull String value, @NotNull Consumer<String> change) {
        return new BlockSetting(name, List.of(), 0, 0, value, change);
    }

    private static BlockSetting number(Component name, List<Component> options, int min, int max, int value, IntConsumer change) {
        return new BlockSetting(name, options, min, max, Integer.toString(value), answer -> {
            try {
                int number = (int) Double.parseDouble(answer);
                if (number != value && number >= min && number <= max) {
                    change.accept(number);
                }
            } catch (NumberFormatException ignored) {
                // Large numbers are typed, which can be anything
            }
        });
    }
}
