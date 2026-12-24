package org.geysermc.hydraulic.neoforge.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// MCProtocolLib is outside the game layer on NeoForge, so Geyser can't be taught to accept these while it reads them.
@Mixin(
        value = ClientboundBlockEntityDataPacket.class,
        targets = "net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData$BlockEntityInfo"
)
public class BlockEntityTypeMixin {
    /**
     * Send modded block entity types as a vanilla one to players without NeoForge, as Geyser fails on types it doesn't
     * know. It ignores the block entity after that, because the type doesn't belong to the block.
     */
    @ModifyExpressionValue(
            method = "<clinit>",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/codec/ByteBufCodecs;registry(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/network/codec/StreamCodec;")
    )
    private static StreamCodec<RegistryFriendlyByteBuf, BlockEntityType<?>> replaceModded(StreamCodec<RegistryFriendlyByteBuf, BlockEntityType<?>> codec) {
        return StreamCodec.of(
                (buf, type) -> codec.encode(buf, buf.getConnectionType().isOther() && isModded(type) ? BlockEntityTypes.FURNACE : type),
                codec
        );
    }

    @Unique
    private static boolean isModded(BlockEntityType<?> type) {
        return !BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type).getNamespace().equals("minecraft");
    }
}
