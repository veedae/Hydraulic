package org.geysermc.hydraulic.fabric.mixin.fabric;

import net.fabricmc.fabric.impl.modprotocol.ModProtocolManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import org.geysermc.geyser.api.GeyserApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mods can ask Fabric to disconnect players who don't have them, which Bedrock players never do.
 */
@Mixin(ModProtocolManager.class)
public class ModProtocolManagerMixin {
    @Inject(
            method = "setupClient(Lnet/minecraft/server/network/ServerConfigurationPacketListenerImpl;Lnet/minecraft/server/MinecraftServer;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void doNotRequireModsOnBedrock(ServerConfigurationPacketListenerImpl handler, MinecraftServer server, CallbackInfo ci) {
        if (GeyserApi.api().isBedrockPlayer(handler.getOwner().id())) ci.cancel();
    }
}
