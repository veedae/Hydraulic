package org.geysermc.hydraulic.menu;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Where the slots of a menu are in the chest that shows it on Bedrock. They are where they are on Java if possible.
 *
 * @param rows how many rows the chest has
 * @param pages the slot of the menu in each slot of the chest, followed by those of the player's inventory, for each page
 */
record MenuLayout(int rows, @NotNull List<int[]> pages) {
    static final int COLUMNS = 9;

    /**
     * There is nothing in this slot of the chest.
     */
    static final int NOTHING = -1;
    /**
     * This slot of the chest is used to get to the previous page.
     */
    static final int PREVIOUS_PAGE = -2;
    /**
     * This slot of the chest is used to get to the next page.
     */
    static final int NEXT_PAGE = -3;

    private static final int MAX_ROWS = 6;
    private static final int MAX_SLOTS = MAX_ROWS * COLUMNS;
    private static final int SLOTS_WITH_PAGES = MAX_SLOTS - COLUMNS;

    // How menus are laid out on Java, in pixels
    private static final int LEFT = 8;
    private static final float SLOT_SIZE = 18;

    /**
     * Lays out a menu.
     *
     * @param slots the slots of the menu
     * @return the layout, or null if the menu doesn't have any slots of its own
     */
    @Nullable
    static MenuLayout of(@NotNull List<Slot> slots) {
        int[] inventory = new int[Inventory.INVENTORY_SIZE];
        Arrays.fill(inventory, NOTHING);

        List<Slot> own = new ArrayList<>();
        for (Slot slot : slots) {
            if (!(slot.container instanceof Inventory)) {
                if (slot.isActive()) {
                    own.add(slot);
                }
            } else if (slot.getContainerSlot() < inventory.length) {
                // The hotbar comes last in a menu
                inventory[Math.floorMod(slot.getContainerSlot() - Inventory.SELECTION_SIZE, inventory.length)] = slot.index;
            }
        }

        if (own.isEmpty()) {
            return null;
        }

        int[] sameAsJava = sameAsJava(own);
        List<int[]> pages = sameAsJava == null ? inOrder(own) : List.of(sameAsJava);
        return new MenuLayout(pages.getFirst().length / COLUMNS, pages.stream().map(page -> concat(page, inventory)).toList());
    }

    private static int @Nullable [] sameAsJava(@NotNull List<Slot> slots) {
        int left = Math.min(LEFT, slots.stream().mapToInt(slot -> slot.x).min().orElseThrow());
        int top = slots.stream().mapToInt(slot -> slot.y).min().orElseThrow();
        int[] shown = new int[MAX_SLOTS];
        Arrays.fill(shown, NOTHING);

        int rows = 0;
        for (Slot slot : slots) {
            int column = Math.round((slot.x - left) / SLOT_SIZE);
            int row = Math.round((slot.y - top) / SLOT_SIZE);
            if (column >= COLUMNS || row >= MAX_ROWS || shown[row * COLUMNS + column] != NOTHING) {
                return null;
            }
            shown[row * COLUMNS + column] = slot.index;
            rows = Math.max(rows, row + 1);
        }
        return Arrays.copyOf(shown, rows * COLUMNS);
    }

    private static List<int[]> inOrder(@NotNull List<Slot> slots) {
        boolean onePage = slots.size() <= MAX_SLOTS;
        int perPage = onePage ? MAX_SLOTS : SLOTS_WITH_PAGES;
        List<int[]> pages = new ArrayList<>();
        for (int start = 0; start < slots.size(); start += perPage) {
            int count = Math.min(perPage, slots.size() - start);
            int[] page = new int[onePage ? (count + COLUMNS - 1) / COLUMNS * COLUMNS : MAX_SLOTS];
            Arrays.fill(page, NOTHING);
            for (int i = 0; i < count; i++) {
                page[i] = slots.get(start + i).index;
            }

            if (start > 0) {
                page[SLOTS_WITH_PAGES] = PREVIOUS_PAGE;
            }
            if (start + count < slots.size()) {
                page[MAX_SLOTS - 1] = NEXT_PAGE;
            }
            pages.add(page);
        }
        return pages;
    }

    private static int[] concat(int @NotNull [] first, int @NotNull [] second) {
        int[] both = Arrays.copyOf(first, first.length + second.length);
        System.arraycopy(second, 0, both, first.length, second.length);
        return both;
    }
}
