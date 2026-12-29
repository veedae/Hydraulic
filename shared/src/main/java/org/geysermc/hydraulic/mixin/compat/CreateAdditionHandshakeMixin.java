package org.geysermc.hydraulic.mixin.compat;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import org.geysermc.geyser.api.GeyserApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * {@literal Create: Crafts & Additions} kicks everyone who doesn't have the same version of it, but Hydraulic converts it for Bedrock players.
 */
@Pseudo
@Mixin(targets = "com.mrh0.createaddition.network.CAHandshake", remap = false)
public class CreateAdditionHandshakeMixin {
    @Inject(method = "configure", at = @At("HEAD"), cancellable = true)
    private static void hydraulic$allowBedrock(ServerConfigurationPacketListenerImpl handler, MinecraftServer server, CallbackInfo ci) {
        if (GeyserApi.api().isBedrockPlayer(handler.getOwner().id())) {
            ci.cancel();
        }
    }
}
