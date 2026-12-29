package org.geysermc.hydraulic.mixin.minecraft;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.IdMap;
import net.minecraft.core.Registry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import org.geysermc.hydraulic.network.StandInCodec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Function;

@Mixin(ByteBufCodecs.class)
public interface ByteBufCodecsMixin {

    @ModifyReturnValue(
            method = "registry(Lnet/minecraft/resources/ResourceKey;Ljava/util/function/Function;)Lnet/minecraft/network/codec/StreamCodec;",
            at = @At("RETURN")
    )
    private static <T, R> StreamCodec<RegistryFriendlyByteBuf, R> hydraulic$useStandIns(
            StreamCodec<RegistryFriendlyByteBuf, R> codec,
            ResourceKey<? extends Registry<T>> registryKey,
            Function<Registry<T>, IdMap<R>> idMap
    ) {
        return StandInCodec.wrap(codec, registryKey, idMap);
    }
}
