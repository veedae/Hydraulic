package org.geysermc.hydraulic.menu;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.geysermc.hydraulic.compat.MenuCompat;
import org.geysermc.hydraulic.menu.screen.ScreenLayout;
import org.geysermc.hydraulic.mixin.minecraft.AbstractContainerMenuAccessor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Where everything in a modded menu goes in the chest shown to a Bedrock player.
 * <p>
 * Slots keep the arrangement they have on the Java screen when it fits in a chest. Otherwise they
 * are shown in reading order, over several pages if there are too many of them.
 *
 * @param pages the cells of each page: the chest's rows, then the main inventory, then the hotbar
 */
public record MenuLayout(@NotNull List<List<MenuCell>> pages) {
    private static final int COLUMNS = 9;
    private static final int MAX_ROWS = 6;
    /** How many cells a chest has at most. */
    public static final int MAX_CELLS = MAX_ROWS * COLUMNS;
    private static final int INVENTORY_SIZE = 36;

    private static final int SLOT_PIXELS = 18;
    private static final int LEFT_MARGIN_PIXELS = 8;
    // Menus hide a slot by moving it far off the screen
    private static final int HIDDEN_PIXELS = -100;

    /**
     * A slot of the modded menu.
     *
     * @param index the slot's index in the menu
     * @param x the horizontal position on the Java screen, in pixels
     * @param y the vertical position on the Java screen, in pixels
     * @param inventorySlot the slot of the player's inventory it shows, or -1 if it shows something else
     */
    public record SlotInfo(int index, int x, int y, int inventorySlot) {
        /**
         * Gets whether Bedrock shows the slot below the chest instead of in it.
         *
         * @return whether it is in the player's main inventory or hotbar
         */
        public boolean isInventory() {
            return this.inventorySlot >= 0 && this.inventorySlot < INVENTORY_SIZE;
        }
    }

    /**
     * Gets the slots a menu shows.
     *
     * @param menu the menu
     * @return the slots
     */
    @NotNull
    public static List<SlotInfo> slots(@NotNull AbstractContainerMenu menu) {
        return menu.slots.stream()
                .filter(slot -> slot.isActive() && slot.x > HIDDEN_PIXELS && slot.y > HIDDEN_PIXELS)
                .map(slot -> new SlotInfo(slot.index, slot.x, slot.y, slot.container instanceof Inventory ? slot.getContainerSlot() : -1))
                .toList();
    }

    /**
     * Gets the cells for the parts of a menu that aren't slots.
     *
     * @param menu the menu
     * @param compat the fixes for the menu
     * @return its buttons and values
     */
    @NotNull
    public static List<MenuCell> extras(@NotNull AbstractContainerMenu menu, @NotNull MenuCompat compat) {
        List<MenuCell> extras = new ArrayList<>();
        List<MenuCompat.Button> buttons = compat.buttons().isEmpty() ? MenuButtons.of(menu) : compat.buttons();
        buttons.forEach(button -> extras.add(new MenuCell.Button(button)));
        if (!((AbstractContainerMenuAccessor) menu).hydraulic$dataSlots().isEmpty()) {
            extras.add(MenuCell.Display.INFO);
        }
        return extras;
    }

    /**
     * Creates the layout for a menu.
     *
     * @param slots the menu's slots
     * @param extras cells to add below the slots, such as buttons
     * @return the layout
     */
    @NotNull
    public static MenuLayout create(@NotNull List<SlotInfo> slots, @NotNull List<MenuCell> extras) {
        List<MenuCell> inventory = inventory(slots);
        List<SlotInfo> menuSlots = slots.stream().filter(slot -> !slot.isInventory()).toList();

        List<MenuCell> chest = arrangeLikeJava(menuSlots);
        if (chest == null || rows(chest) + rows(extras) > MAX_ROWS) {
            chest = arrangeInOrder(menuSlots);
        }
        if (rows(chest) + rows(extras) > MAX_ROWS) {
            return paged(chest, extras, inventory);
        }

        List<MenuCell> page = padded(chest);
        page.addAll(extras);
        page = padded(page);
        page.addAll(inventory);
        return new MenuLayout(List.of(page));
    }

    /**
     * Creates the layout for a menu whose Bedrock screen looks like its Java one. The chest has the slots in the order
     * of the screen, then the extras.
     *
     * @param screen where the screen has its slots
     * @param slots the menu's slots
     * @param extras cells to add next to the screen, such as buttons
     * @return the layout, or {@code null} if the menu has other slots than the screen
     */
    @Nullable
    public static MenuLayout onScreen(@NotNull ScreenLayout screen, @NotNull List<SlotInfo> slots, @NotNull List<MenuCell> extras) {
        List<MenuCell> page = new ArrayList<>(Collections.nCopies(screenRows(screen) * COLUMNS, MenuCell.Display.EMPTY));
        if (screen.slots().size() + extras.size() > page.size()) {
            return null;
        }

        for (SlotInfo slot : slots) {
            if (!slot.isInventory()) {
                int cell = screen.slots().indexOf(ScreenLayout.Position.of(slot));
                if (cell == -1) {
                    return null;
                }
                page.set(cell, new MenuCell.Slot(slot.index()));
            }
        }
        copy(extras, page, screen.slots().size());
        page.addAll(inventory(slots));
        return new MenuLayout(List.of(page));
    }

    /**
     * Gets how many rows the chest behind a screen has, leaving space for extras.
     *
     * @param screen where the screen has its slots
     * @return the number of rows
     */
    public static int screenRows(@NotNull ScreenLayout screen) {
        return Math.min(MAX_ROWS, (screen.slots().size() + COLUMNS - 1) / COLUMNS + 1);
    }

    /**
     * Gets how many rows the chest has.
     *
     * @return the number of rows
     */
    public int rows() {
        return this.pages.getFirst().size() / COLUMNS - INVENTORY_SIZE / COLUMNS;
    }

    /**
     * Places each slot in the cell closest to where the Java screen has it.
     *
     * @return the cells, or {@code null} if the slots don't fit in a chest that way
     */
    @Nullable
    private static List<MenuCell> arrangeLikeJava(@NotNull List<SlotInfo> slots) {
        int top = slots.stream().mapToInt(SlotInfo::y).min().orElse(0);
        List<MenuCell> cells = fillers(MAX_ROWS * COLUMNS);
        int usedRows = 1;
        for (SlotInfo slot : slots) {
            int column = Math.round((slot.x() - LEFT_MARGIN_PIXELS) / (float) SLOT_PIXELS);
            int row = Math.round((slot.y() - top) / (float) SLOT_PIXELS);
            if (column < 0 || column >= COLUMNS || row >= MAX_ROWS) {
                return null;
            }

            MenuCell previous = cells.set(row * COLUMNS + column, new MenuCell.Slot(slot.index()));
            if (previous != MenuCell.Display.FILLER) {
                return null;
            }
            usedRows = Math.max(usedRows, row + 1);
        }
        return cells.subList(0, usedRows * COLUMNS);
    }

    @NotNull
    private static List<MenuCell> arrangeInOrder(@NotNull List<SlotInfo> slots) {
        return slots.stream()
                .sorted(Comparator.comparingInt(SlotInfo::y).thenComparingInt(SlotInfo::x))
                .<MenuCell>map(slot -> new MenuCell.Slot(slot.index()))
                .toList();
    }

    /**
     * Splits the cells over pages, with the last row of each left for the extras between two arrows.
     */
    @NotNull
    private static MenuLayout paged(@NotNull List<MenuCell> cells, @NotNull List<MenuCell> extras, @NotNull List<MenuCell> inventory) {
        int pageSize = (MAX_ROWS - 1) * COLUMNS;
        int pageCount = (cells.size() + pageSize - 1) / pageSize;

        List<List<MenuCell>> pages = new ArrayList<>();
        for (int index = 0; index < pageCount; index++) {
            List<MenuCell> page = fillers(MAX_ROWS * COLUMNS);
            copy(cells.subList(index * pageSize, Math.min((index + 1) * pageSize, cells.size())), page, 0);
            copy(extras.subList(0, Math.min(extras.size(), COLUMNS - 2)), page, pageSize + 1);
            if (index > 0) {
                page.set(pageSize, new MenuCell.TurnPage(index - 1));
            }
            if (index < pageCount - 1) {
                page.set(page.size() - 1, new MenuCell.TurnPage(index + 1));
            }
            page.addAll(inventory);
            pages.add(page);
        }
        return new MenuLayout(pages);
    }

    private static void copy(@NotNull List<MenuCell> from, @NotNull List<MenuCell> to, int offset) {
        for (int i = 0; i < from.size(); i++) {
            to.set(offset + i, from.get(i));
        }
    }

    /**
     * Gets the cells below the chest, where slots the menu doesn't have can't be used.
     */
    @NotNull
    private static List<MenuCell> inventory(@NotNull List<SlotInfo> slots) {
        List<MenuCell> cells = fillers(INVENTORY_SIZE);
        for (int slot = 0; slot < INVENTORY_SIZE; slot++) {
            cells.set(inventoryCell(slot), new MenuCell.InventorySlot(slot));
        }
        slots.stream().filter(SlotInfo::isInventory).forEach(slot -> cells.set(inventoryCell(slot.inventorySlot()), new MenuCell.Slot(slot.index())));
        return cells;
    }

    /**
     * The hotbar has the first slots of an inventory, but comes last in a menu.
     */
    private static int inventoryCell(int inventorySlot) {
        return Math.floorMod(inventorySlot - COLUMNS, INVENTORY_SIZE);
    }

    @NotNull
    private static List<MenuCell> fillers(int count) {
        return new ArrayList<>(Collections.nCopies(count, MenuCell.Display.FILLER));
    }

    /**
     * Fills up the last row, always leaving at least one.
     */
    @NotNull
    private static List<MenuCell> padded(@NotNull List<MenuCell> cells) {
        List<MenuCell> padded = fillers(Math.max(1, rows(cells)) * COLUMNS);
        copy(cells, padded, 0);
        return padded;
    }

    private static int rows(@NotNull List<MenuCell> cells) {
        return (cells.size() + COLUMNS - 1) / COLUMNS;
    }
}
