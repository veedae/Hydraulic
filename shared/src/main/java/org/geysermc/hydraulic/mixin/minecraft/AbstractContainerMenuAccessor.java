package org.geysermc.hydraulic.mixin.minecraft;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/**
 * Exposes the values a menu keeps in sync with its screen, such as the progress of a machine.
 */
@Mixin(AbstractContainerMenu.class)
public interface AbstractContainerMenuAccessor {
    /**
     * Gets the type of the menu.
     *
     * @return the type, or {@code null} for menus that aren't opened by their type
     */
    @Nullable
    @Accessor("menuType")
    MenuType<?> hydraulic$menuType();

    /**
     * Gets the values the menu keeps in sync.
     *
     * @return the values
     */
    @Accessor("dataSlots")
    List<DataSlot> hydraulic$dataSlots();
}
