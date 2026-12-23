package org.geysermc.hydraulic.fabric.test.menu;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.geysermc.hydraulic.fabric.test.ModItems;
import org.geysermc.hydraulic.fabric.test.ModMenus;

/**
 * A machine with two inputs, an output nothing can be put in, buttons and a progress bar.
 */
public class MachineMenu extends AbstractContainerMenu {
    public static final int OUTPUT = 2;
    public static final int BUTTON_START = 0;
    public static final int BUTTON_RESET = 1;

    private final Container container = new SimpleContainer(3);
    private final ContainerData progress = new SimpleContainerData(2);

    public MachineMenu(int containerId, Inventory inventory) {
        super(ModMenus.MACHINE, containerId);
        this.addSlot(new Slot(this.container, 0, 44, 17));
        this.addSlot(new Slot(this.container, 1, 44, 53));
        this.addSlot(new Slot(this.container, OUTPUT, 116, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        this.addStandardInventorySlots(inventory, 8, 84);
        this.addDataSlots(this.progress);
        this.progress.set(1, 100);
    }

    public int progress() {
        return this.progress.get(0);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        switch (button) {
            case BUTTON_START -> {
                this.progress.set(0, 50);
                ItemStack output = new ItemStack(Items.DIAMOND);
                output.set(ModItems.CHARGE, 5);
                this.container.setItem(OUTPUT, output);
            }
            case BUTTON_RESET -> {
                this.progress.set(0, 0);
                this.container.setItem(OUTPUT, ItemStack.EMPTY);
            }
            default -> {
                return false;
            }
        }
        return true;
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
