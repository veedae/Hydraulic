package org.geysermc.hydraulic.mixin.minecraft;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import org.geysermc.hydraulic.network.BedrockBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DataComponentPatch.class)
public class DataComponentPatchMixin {

    /**
     * Leaves out the data of mods on items for Bedrock players, as Geyser can't read an item with any.
     */
    @ModifyReturnValue(method = "createStreamCodec", at = @At("RETURN"))
    private static StreamCodec<RegistryFriendlyByteBuf, DataComponentPatch> hydraulic$leaveOutModded(StreamCodec<RegistryFriendlyByteBuf, DataComponentPatch> codec) {
        return StreamCodec.of(
                (buffer, patch) -> codec.encode(buffer, BedrockBuffer.isBedrock(buffer) ? patch.forget(DataComponentPatchMixin::hydraulic$isModded) : patch),
                codec
        );
    }

    @Unique
    private static boolean hydraulic$isModded(DataComponentType<?> type) {
        Identifier id = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
        return id != null && !id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE);
    }
}
