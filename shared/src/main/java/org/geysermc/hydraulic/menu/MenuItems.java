package org.geysermc.hydraulic.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import org.geysermc.hydraulic.compat.MenuCompat;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * The items that stand in for the parts of a menu that aren't slots.
 */
final class MenuItems {
    private static final Pattern VALUE = Pattern.compile("\\{(\\d{1,3})}");

    private MenuItems() {
    }

    @NotNull
    static ItemStack filler() {
        return named(Items.STAINED_GLASS_PANE.pick(DyeColor.GRAY), Component.literal(" "));
    }

    @NotNull
    static ItemStack button(@NotNull MenuCompat.Button button) {
        return named(button.icon(), Component.literal(button.name()));
    }

    @NotNull
    static ItemStack settings() {
        return named(Items.COMPARATOR, Component.literal("Settings"));
    }

    @NotNull
    static ItemStack turnPage(int page) {
        return named(Items.ARROW, Component.literal("Page " + (page + 1)));
    }

    /**
     * Lists the values the menu's screen would draw, such as how far along a machine is.
     *
     * @param values the values
     * @param descriptions lines with places for the values, or none to list just the values
     */
    @NotNull
    static ItemStack info(int @NotNull [] values, @NotNull List<String> descriptions) {
        ItemStack item = named(Items.CLOCK, Component.literal("Status"));
        List<String> templates = descriptions.isEmpty()
                ? IntStream.range(0, values.length).mapToObj(i -> (i + 1) + ": {" + i + "}").toList()
                : descriptions;
        item.set(DataComponents.LORE, new ItemLore(templates.stream()
                .map(template -> plain(Component.literal(fillIn(template, values)), ChatFormatting.GRAY))
                .toList()));
        return item;
    }

    @NotNull
    private static String fillIn(@NotNull String template, int @NotNull [] values) {
        return VALUE.matcher(template).replaceAll(match -> {
            int index = Integer.parseInt(match.group(1));
            return index < values.length ? String.valueOf(values[index]) : "?";
        });
    }

    @NotNull
    private static ItemStack named(@NotNull Item icon, @NotNull Component name) {
        ItemStack item = new ItemStack(icon);
        item.set(DataComponents.CUSTOM_NAME, plain(name, ChatFormatting.WHITE));
        return item;
    }

    /**
     * Custom names and lore are in italics unless they say otherwise.
     */
    @NotNull
    private static Component plain(@NotNull Component text, @NotNull ChatFormatting color) {
        return text.copy().withStyle(style -> style.withItalic(false).withColor(color));
    }
}
