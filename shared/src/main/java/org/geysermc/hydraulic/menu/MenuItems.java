package org.geysermc.hydraulic.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * The items that stand in for the parts of a menu that aren't slots.
 */
final class MenuItems {
    private MenuItems() {
    }

    @NotNull
    static ItemStack filler() {
        return named(Items.STAINED_GLASS_PANE.pick(DyeColor.GRAY), Component.literal(" "));
    }

    @NotNull
    static ItemStack button(int id) {
        return named(Items.STONE_BUTTON, Component.literal("Button " + (id + 1)));
    }

    @NotNull
    static ItemStack turnPage(int page) {
        return named(Items.ARROW, Component.literal("Page " + (page + 1)));
    }

    /**
     * Lists the values the menu's screen would draw, such as how far along a machine is.
     */
    @NotNull
    static ItemStack info(int @NotNull [] values) {
        ItemStack item = named(Items.CLOCK, Component.literal("Status"));
        List<Component> lines = new ArrayList<>();
        for (int i = 0; i < values.length; i++) {
            lines.add(plain(Component.literal((i + 1) + ": " + values[i]), ChatFormatting.GRAY));
        }
        item.set(DataComponents.LORE, new ItemLore(lines));
        return item;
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
