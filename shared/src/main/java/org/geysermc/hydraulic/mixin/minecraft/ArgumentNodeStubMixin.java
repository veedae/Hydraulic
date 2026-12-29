package org.geysermc.hydraulic.mixin.minecraft;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.commands.synchronization.ArgumentTypeInfos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import org.geysermc.hydraulic.network.BedrockBuffer;
import org.geysermc.hydraulic.util.VanillaIds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Shows the arguments that mods add to commands as text, as Geyser drops all commands because of one it can't read.
 */
@Mixin(targets = "net.minecraft.network.protocol.game.ClientboundCommandsPacket$ArgumentNodeStub")
public class ArgumentNodeStubMixin {
    @ModifyVariable(
            method = "serializeCap(Lnet/minecraft/network/FriendlyByteBuf;Lnet/minecraft/commands/synchronization/ArgumentTypeInfo$Template;)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private static ArgumentTypeInfo.Template<?> hydraulic$useText(ArgumentTypeInfo.Template<?> argument, FriendlyByteBuf buffer) {
        if (!(buffer instanceof BedrockBuffer bedrock) || !bedrock.hydraulic$isBedrock()) {
            return argument;
        }

        Identifier id = BuiltInRegistries.COMMAND_ARGUMENT_TYPE.getKey(argument.type());
        return id == null || VanillaIds.isVanilla(id) ? argument : ArgumentTypeInfos.unpack(StringArgumentType.string());
    }
}
