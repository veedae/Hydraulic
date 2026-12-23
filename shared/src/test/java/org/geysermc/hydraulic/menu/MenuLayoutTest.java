package org.geysermc.hydraulic.menu;

import org.geysermc.hydraulic.menu.screen.ScreenLayout;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenuLayoutTest {
    @Test
    void keepsTheArrangementOfTheJavaScreen() {
        // A furnace: input above fuel, output to the right
        List<MenuLayout.SlotInfo> slots = new ArrayList<>(List.of(slot(0, 56, 17), slot(1, 56, 53), slot(2, 116, 35)));
        addInventory(slots);

        MenuLayout layout = MenuLayout.create(slots, List.of());

        assertEquals(1, layout.pages().size());
        assertEquals(3, layout.rows());
        assertEquals(3, cellOf(layout, 0, 0));
        assertEquals(2 * 9 + 3, cellOf(layout, 0, 1));
        assertEquals(9 + 6, cellOf(layout, 0, 2));
    }

    @Test
    void putsTheHotbarLast() {
        List<MenuLayout.SlotInfo> slots = new ArrayList<>(List.of(slot(0, 80, 35)));
        addInventory(slots);

        List<MenuCell> page = MenuLayout.create(slots, List.of()).pages().getFirst();

        // The menu added the hotbar first, as inventory slot 0
        assertEquals(new MenuCell.Slot(1), page.get(9 + 27));
        assertEquals(new MenuCell.Slot(1 + 9), page.get(9));
    }

    @Test
    void showsInventorySlotsTheMenuLeavesOut() {
        List<MenuCell> page = MenuLayout.create(List.of(slot(0, 80, 35)), List.of()).pages().getFirst();

        assertEquals(new MenuCell.InventorySlot(9), page.get(9));
        assertEquals(new MenuCell.InventorySlot(8), page.getLast());
    }

    @Test
    void addsExtrasBelowTheSlots() {
        List<MenuCell> page = MenuLayout.create(List.of(slot(0, 8, 8)), List.of(MenuCell.Display.INFO)).pages().getFirst();

        assertEquals(new MenuCell.Slot(0), page.get(0));
        assertEquals(MenuCell.Display.INFO, page.get(9));
    }

    @Test
    void usesReadingOrderWhenTheScreenIsWiderThanAChest() {
        List<MenuLayout.SlotInfo> slots = grid(12, 2);

        MenuLayout layout = MenuLayout.create(slots, List.of());

        assertEquals(3, layout.rows());
        assertEquals(11, cellOf(layout, 0, 11));
        assertEquals(12, cellOf(layout, 0, 12));
    }

    @Test
    void splitsLargeMenusIntoPages() {
        MenuLayout layout = MenuLayout.create(grid(12, 9), List.of(MenuCell.Display.INFO));

        assertEquals(3, layout.pages().size());
        assertEquals(6, layout.rows());
        for (int index = 0; index < 108; index++) {
            assertEquals(index % 45, cellOf(layout, index / 45, index));
        }
        assertEquals(new MenuCell.TurnPage(1), layout.pages().getFirst().get(53));
        assertEquals(new MenuCell.TurnPage(0), layout.pages().get(1).get(45));
        assertTrue(layout.pages().stream().allMatch(page -> page.contains(MenuCell.Display.INFO)));
    }

    @Test
    void neverPutsTwoSlotsInOneCell() {
        MenuLayout layout = MenuLayout.create(List.of(slot(0, 8, 8), slot(1, 12, 8)), List.of());

        assertEquals(0, cellOf(layout, 0, 0));
        assertEquals(1, cellOf(layout, 0, 1));
    }

    private static int cellOf(MenuLayout layout, int page, int slot) {
        return layout.pages().get(page).indexOf(new MenuCell.Slot(slot));
    }

    @Test
    void putsSlotsInTheOrderOfTheScreen() {
        ScreenLayout screen = ScreenLayout.of("Menu", List.of(slot(0, 116, 35), slot(1, 44, 17)));

        List<MenuCell> page = MenuLayout.onScreen(screen, List.of(slot(0, 116, 35), slot(1, 44, 17)), List.of(MenuCell.Display.INFO)).pages().getFirst();

        assertEquals(List.of(new MenuCell.Slot(1), new MenuCell.Slot(0), MenuCell.Display.INFO, MenuCell.Display.EMPTY), page.subList(0, 4));
    }

    @Test
    void hasNoLayoutForAScreenWithOtherSlots() {
        ScreenLayout screen = ScreenLayout.of("Menu", List.of(slot(0, 116, 35)));

        assertNull(MenuLayout.onScreen(screen, List.of(slot(0, 44, 17)), List.of()));
    }

    private static MenuLayout.SlotInfo slot(int index, int x, int y) {
        return new MenuLayout.SlotInfo(index, x, y, -1);
    }

    private static List<MenuLayout.SlotInfo> grid(int columns, int rows) {
        List<MenuLayout.SlotInfo> slots = new ArrayList<>();
        for (int index = 0; index < columns * rows; index++) {
            slots.add(slot(index, 8 + index % columns * 18, 8 + index / columns * 18));
        }
        return slots;
    }

    private static void addInventory(List<MenuLayout.SlotInfo> slots) {
        for (int inventorySlot = 0; inventorySlot < 36; inventorySlot++) {
            slots.add(new MenuLayout.SlotInfo(slots.size(), 8 + inventorySlot % 9 * 18, 84 + inventorySlot / 9 * 18, inventorySlot));
        }
    }
}
