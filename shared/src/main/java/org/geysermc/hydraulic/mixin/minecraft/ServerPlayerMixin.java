package org.geysermc.hydraulic.mixin.minecraft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.geysermc.hydraulic.entity.ItemHolderDisplay;
import org.geysermc.hydraulic.menu.MenuTranslator;
import org.geysermc.hydraulic.menu.MenuTranslatorHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells the menu translator when a player opens or closes a menu, and shows the items in the blocks around them.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin implements MenuTranslatorHolder, ItemHolderDisplay.Owner {
    @Unique
    private final MenuTranslator hydraulic$menuTranslator = new MenuTranslator((ServerPlayer) (Object) this);

    @Unique
    private final ItemHolderDisplay hydraulic$items = new ItemHolderDisplay((ServerPlayer) (Object) this);

    @Override
    public MenuTranslator hydraulic$menuTranslator() {
        return this.hydraulic$menuTranslator;
    }

    @Override
    public ItemHolderDisplay hydraulic$items() {
        return this.hydraulic$items;
    }

    // Runs just before the menu sends its contents
    @Inject(method = "initMenu", at = @At("HEAD"))
    private void hydraulic$opened(AbstractContainerMenu menu, CallbackInfo ci) {
        this.hydraulic$menuTranslator.opened(menu);
    }

    @Inject(method = "doCloseContainer", at = @At("HEAD"))
    private void hydraulic$closed(CallbackInfo ci) {
        this.hydraulic$menuTranslator.closed();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void hydraulic$showItems(CallbackInfo ci) {
        this.hydraulic$items.tick();
    }
}
