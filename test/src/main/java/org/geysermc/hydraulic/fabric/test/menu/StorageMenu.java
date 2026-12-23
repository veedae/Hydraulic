package org.geysermc.hydraulic.fabric.test.menu;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.geysermc.hydraulic.fabric.test.ModMenus;

/**
 * More slots than any vanilla chest has, in rows wider than one.
 */
public class StorageMenu extends AbstractContainerMenu {
    public static final int COLUMNS = 12;
    public static final int ROWS = 9;

    private final Container container = new SimpleContainer(COLUMNS * ROWS);

    public StorageMenu(int containerId, Inventory inventory, int ignoredTier) {
        super(ModMenus.STORAGE, containerId);
        for (int slot = 0; slot < COLUMNS * ROWS; slot++) {
            this.addSlot(new Slot(this.container, slot, 8 + slot % COLUMNS * 18, 18 + slot / COLUMNS * 18));
        }
        this.addStandardInventorySlots(inventory, 35, 194);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.clearContainer(player, this.container);
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
