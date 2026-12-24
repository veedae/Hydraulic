package org.geysermc.hydraulic.menu;

import org.geysermc.hydraulic.api.SettingsMenu;

import org.geysermc.hydraulic.compat.MenuCompat;

/**
 * What one slot of the chest shown to a Bedrock player stands for.
 */
public sealed interface MenuCell {
    /**
     * A slot of the modded menu.
     *
     * @param index the slot's index in the menu
     */
    record Slot(int index) implements MenuCell {
    }

    /**
     * A slot of the player's inventory that the modded menu doesn't have, so it is shown but can't be used.
     *
     * @param slot the slot in the player's inventory
     */
    record InventorySlot(int slot) implements MenuCell {
    }

    /**
     * A button of the modded menu.
     *
     * @param button the button
     */
    record Button(MenuCompat.Button button) implements MenuCell {
    }

    /**
     * A button that shows the settings of a {@link SettingsMenu} that also has slots.
     */
    record Settings() implements MenuCell {
    }

    /**
     * A button that shows another page.
     *
     * @param page the page to show
     */
    record TurnPage(int page) implements MenuCell {
    }

    /**
     * A cell without anything to click.
     */
    enum Display implements MenuCell {
        /** Fills a gap between slots. */
        FILLER,
        /** Isn't on the screen. */
        EMPTY,
        /** Lists the menu's values, such as its progress. */
        INFO
    }
}
