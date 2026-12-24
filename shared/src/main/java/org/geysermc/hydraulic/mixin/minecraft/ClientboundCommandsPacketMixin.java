package org.geysermc.hydraulic.mixin.minecraft;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import org.geysermc.hydraulic.action.BedrockCommandInspector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ClientboundCommandsPacket.class)
public class ClientboundCommandsPacketMixin {
    @ModifyArg(
            method = "createEntry",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundCommandsPacket$ArgumentNodeStub;<init>(Ljava/lang/String;Lnet/minecraft/commands/synchronization/ArgumentTypeInfo$Template;Lnet/minecraft/resources/Identifier;)V")
    )
    private static ArgumentTypeInfo.Template<?> replaceModdedType(
            ArgumentTypeInfo.Template<?> type, @Local(argsOnly = true) ClientboundCommandsPacket.NodeInspector<?> inspector
    ) {
        return inspector instanceof BedrockCommandInspector ? BedrockCommandInspector.readable(type) : type;
    }
}
