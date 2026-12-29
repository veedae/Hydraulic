package org.geysermc.hydraulic.mixin.compat;

import net.minecraft.server.level.ServerPlayer;
import org.geysermc.geyser.api.GeyserApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Village Quest kicks everyone who doesn't have the same version of it, but Hydraulic converts it for Bedrock players.
 */
@Pseudo
@Mixin(targets = "de.quest.network.ProgressionProtocol", remap = false)
public class VillageQuestProtocolMixin {
    @Inject(method = "require", at = @At("HEAD"), cancellable = true)
    private static void hydraulic$allowBedrock(ServerPlayer player, CallbackInfoReturnable<Boolean> cir) {
        if (player != null && GeyserApi.api().isBedrockPlayer(player.getUUID())) {
            cir.setReturnValue(true);
        }
    }
}
