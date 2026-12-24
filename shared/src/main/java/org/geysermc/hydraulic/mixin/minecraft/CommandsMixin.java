package org.geysermc.hydraulic.mixin.minecraft;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.server.level.ServerPlayer;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.hydraulic.action.BedrockCommandInspector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Commands.class)
public class CommandsMixin {
    @ModifyArg(
            method = "sendCommands",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundCommandsPacket;<init>(Lcom/mojang/brigadier/tree/RootCommandNode;Lnet/minecraft/network/protocol/game/ClientboundCommandsPacket$NodeInspector;)V")
    )
    private ClientboundCommandsPacket.NodeInspector<CommandSourceStack> markBedrock(
            ClientboundCommandsPacket.NodeInspector<CommandSourceStack> inspector, @Local(argsOnly = true) ServerPlayer player
    ) {
        return GeyserApi.api().isBedrockPlayer(player.getUUID()) ? new BedrockCommandInspector(inspector) : inspector;
    }
}
