package org.geysermc.hydraulic.mixin.create;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerGamePacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "com.zurrtum.create.infrastructure.packet.c2s.RedstoneRequesterConfigurationPacket", remap = false)
public interface RedstoneRequesterConfigurationPacketAccessor {
    @Accessor("CODEC")
    static StreamCodec<RegistryFriendlyByteBuf, Packet<ServerGamePacketListener>> hydraulic$getCodec() {
        throw new AssertionError();
    }
}
