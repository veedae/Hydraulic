package org.geysermc.hydraulic.menu;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MenuLayoutTest {
    private final List<Slot> slots = new ArrayList<>();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void keepsWhereSlotsAre() {
        // The same as a furnace
        this.addSlot(56, 17);
        this.addSlot(56, 53);
        this.addSlot(116, 35);

        MenuLayout layout = MenuLayout.of(this.slots);
        int[] page = layout.pages().getFirst();
        assertEquals(3, layout.rows());
        assertEquals(1, layout.pages().size());
        assertEquals(0, page[3]);
        assertEquals(1, page[2 * MenuLayout.COLUMNS + 3]);
        assertEquals(2, page[MenuLayout.COLUMNS + 6]);
        assertEquals(MenuLayout.NOTHING, page[0]);
    }

    @Test
    void putsOverlappingSlotsNextToEachOther() {
        for (int i = 0; i < 12; i++) {
            this.addSlot(0, 0);
        }

        MenuLayout layout = MenuLayout.of(this.slots);
        int[] page = layout.pages().getFirst();
        assertEquals(2, layout.rows());
        assertEquals(11, page[11]);
        assertEquals(MenuLayout.NOTHING, page[12]);
    }

    @Test
    void splitsLargeMenusIntoPages() {
        for (int i = 0; i < 100; i++) {
            this.addSlot(8 + i % 9 * 18, 18 + i / 9 * 18);
        }

        MenuLayout layout = MenuLayout.of(this.slots);
        assertEquals(6, layout.rows());
        assertEquals(3, layout.pages().size());
        assertEquals(MenuLayout.NOTHING, layout.pages().getFirst()[45]);
        assertEquals(MenuLayout.NEXT_PAGE, layout.pages().getFirst()[53]);
        assertEquals(45, layout.pages().get(1)[0]);
        assertEquals(MenuLayout.PREVIOUS_PAGE, layout.pages().get(1)[45]);
        assertEquals(99, layout.pages().get(2)[9]);
        assertEquals(MenuLayout.NOTHING, layout.pages().get(2)[53]);
    }

    @Test
    void cannotShowMenusWithoutSlots() {
        assertNull(MenuLayout.of(this.slots));
    }

    private void addSlot(int x, int y) {
        Slot slot = new Slot(new SimpleContainer(1), 0, x, y);
        slot.index = this.slots.size();
        this.slots.add(slot);
    }
}
