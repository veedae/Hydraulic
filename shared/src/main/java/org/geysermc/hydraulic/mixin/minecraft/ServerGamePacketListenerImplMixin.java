package org.geysermc.hydraulic.mixin.minecraft;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.geysermc.hydraulic.menu.BedrockMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Shadow
    public ServerPlayer player;

    /**
     * Makes what Bedrock players do in the chest that shows the menu of a mod happen in that menu.
     */
    @Inject(
            method = "handleContainerClick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V"),
            cancellable = true
    )
    private void hydraulic$clickMenu(ServerboundContainerClickPacket packet, CallbackInfo ci, @Local(argsOnly = true) LocalRef<ServerboundContainerClickPacket> click) {
        AbstractContainerMenu menu = this.player.containerMenu;
        if (menu.containerId != packet.containerId() || !(((AbstractContainerMenuAccessor) menu).hydraulic$synchronizer() instanceof BedrockMenu shown)) {
            return;
        }

        ServerboundContainerClickPacket translated = shown.translate(packet);
        if (translated == null) {
            ci.cancel();
        } else {
            click.set(translated);
        }
    }
}
