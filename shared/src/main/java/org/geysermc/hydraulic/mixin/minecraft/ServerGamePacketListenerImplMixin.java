package org.geysermc.hydraulic.mixin.minecraft;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.geysermc.hydraulic.entity.UsableBlock;
import org.geysermc.hydraulic.menu.MenuTranslatorHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Translates what Bedrock players click in the chests shown for modded menus, and tap in structures made of blocks.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Shadow
    public ServerPlayer player;

    // The first thing done on the server thread, once the packet is no longer on the network thread
    @Inject(
            method = "handleContainerClick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V"),
            cancellable = true
    )
    private void hydraulic$clickMenu(ServerboundContainerClickPacket packet, CallbackInfo ci) {
        if (((MenuTranslatorHolder) this.player).hydraulic$menuTranslator().click(packet)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "handleContainerClose",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;doCloseContainer()V"),
            cancellable = true
    )
    private void hydraulic$closeMenu(ServerboundContainerClosePacket packet, CallbackInfo ci) {
        if (((MenuTranslatorHolder) this.player).hydraulic$menuTranslator().close()) {
            ci.cancel();
        }
    }

    @ModifyExpressionValue(
            method = "handleInteract",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;getEntityOrPart(I)Lnet/minecraft/world/entity/Entity;")
    )
    private Entity hydraulic$findUsableBlock(Entity entity, ServerboundInteractPacket packet) {
        return entity == null ? UsableBlock.find(packet.entityId()) : entity;
    }
}
