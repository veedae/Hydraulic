package org.geysermc.hydraulic.action;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.commands.synchronization.ArgumentTypeInfos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Marks the commands that are sent to a Bedrock player. Geyser can't read any of them if one has an argument of a type
 * that a mod adds, so those are sent as text.
 */
public record BedrockCommandInspector(
        @NotNull ClientboundCommandsPacket.NodeInspector<CommandSourceStack> original
) implements ClientboundCommandsPacket.NodeInspector<CommandSourceStack> {
    /**
     * Gets the type that Geyser is told for an argument.
     *
     * @param type the type of the argument
     * @return the type itself, or text if it is from a mod
     */
    @NotNull
    public static ArgumentTypeInfo.Template<?> readable(@NotNull ArgumentTypeInfo.Template<?> type) {
        Identifier id = BuiltInRegistries.COMMAND_ARGUMENT_TYPE.getKey(type.type());
        boolean vanilla = id != null && (id.getNamespace().equals("minecraft") || id.getNamespace().equals("brigadier"));
        return vanilla ? type : ArgumentTypeInfos.unpack(StringArgumentType.string());
    }

    @Override
    @Nullable
    public Identifier suggestionId(ArgumentCommandNode<CommandSourceStack, ?> node) {
        return this.original.suggestionId(node);
    }

    @Override
    public boolean isExecutable(CommandNode<CommandSourceStack> node) {
        return this.original.isExecutable(node);
    }

    @Override
    public boolean isRestricted(CommandNode<CommandSourceStack> node) {
        return this.original.isRestricted(node);
    }
}
