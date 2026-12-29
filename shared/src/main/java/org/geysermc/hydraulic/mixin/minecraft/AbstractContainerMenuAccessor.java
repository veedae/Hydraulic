package org.geysermc.hydraulic.mixin.minecraft;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.inventory.MenuType;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes what a menu is, and what shows it to its player.
 */
@Mixin(AbstractContainerMenu.class)
public interface AbstractContainerMenuAccessor {

    /**
     * Gets the type of the menu.
     *
     * @return the type, or null if it doesn't have one
     */
    @Accessor("menuType")
    @Nullable
    MenuType<?> hydraulic$menuType();

    /**
     * Gets what sends the menu's contents to its player.
     *
     * @return the synchronizer, or null if the menu hasn't been opened yet
     */
    @Accessor("synchronizer")
    @Nullable
    ContainerSynchronizer hydraulic$synchronizer();

    /**
     * Sets what sends the menu's contents to its player, even if the menu would rather use its own.
     *
     * @param synchronizer the synchronizer
     */
    @Accessor("synchronizer")
    void hydraulic$setSynchronizer(ContainerSynchronizer synchronizer);
}
