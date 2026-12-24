package org.geysermc.hydraulic.mixin.create;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.geysermc.hydraulic.menu.StockMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Pseudo
@Mixin(targets = "com.zurrtum.create.content.logistics.packager.InventorySummary", remap = false)
public abstract class InventorySummaryMixin {
    @Shadow
    public abstract List<BigItemStackAccessor> getStacksByCount();

    @Inject(method = "divideAndSendTo", at = @At("HEAD"))
    private void hydraulic$setStock(ServerPlayer player, BlockPos ticker, CallbackInfo ci) {
        if (player.containerMenu instanceof StockMenu menu) {
            menu.hydraulic$setStock(ticker, this.getStacksByCount());
        }
    }
}
