package org.geysermc.hydraulic.mixin.minecraft;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.geysermc.hydraulic.network.BedrockBuffer;
import org.geysermc.hydraulic.particle.ModdedParticles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ParticleTypes.class)
public class ParticleTypesMixin {

    /**
     * Sends smoke in place of the particles of mods that are part of something else, such as an explosion, as Geyser
     * can't read those. {@link ModdedParticles} shows the ones that are sent by themselves.
     */
    @ModifyExpressionValue(
            method = "<clinit>",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/codec/StreamCodec;dispatch(Ljava/util/function/Function;Ljava/util/function/Function;)Lnet/minecraft/network/codec/StreamCodec;")
    )
    private static StreamCodec<RegistryFriendlyByteBuf, ParticleOptions> hydraulic$replaceModded(StreamCodec<RegistryFriendlyByteBuf, ParticleOptions> codec) {
        return StreamCodec.of(
                (buffer, particle) -> codec.encode(buffer, BedrockBuffer.isBedrock(buffer) && ModdedParticles.isModded(particle) ? ParticleTypes.POOF : particle),
                codec
        );
    }
}
