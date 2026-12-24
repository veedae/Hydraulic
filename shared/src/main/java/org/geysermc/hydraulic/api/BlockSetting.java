package org.geysermc.hydraulic.api;

import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.IntConsumer;

/**
 * A setting of a block.
 *
 * @param name the name of the setting
 * @param options the names of the values, empty if the value is a number to choose
 * @param min the lowest value
 * @param max the highest value
 * @param value the value now
 * @param change called with the new value when a player changes it
 */
public record BlockSetting(
        @NotNull Component name,
        @NotNull List<Component> options,
        int min,
        int max,
        int value,
        @NotNull IntConsumer change
) {
    /**
     * Creates a setting that is a number.
     */
    @NotNull
    public static BlockSetting number(@NotNull Component name, int min, int max, int value, @NotNull IntConsumer change) {
        return new BlockSetting(name, List.of(), min, max, value, change);
    }

    /**
     * Creates a setting that is one of some options. Its value is the index of the option.
     */
    @NotNull
    public static BlockSetting choice(@NotNull Component name, @NotNull List<Component> options, int value, @NotNull IntConsumer change) {
        return new BlockSetting(name, options, 0, options.size() - 1, value, change);
    }
}
