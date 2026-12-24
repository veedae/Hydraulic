package org.geysermc.hydraulic.neoforge.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// MCProtocolLib is outside the game layer on NeoForge, so Geyser can't be taught to skip these while it reads an item.
@Mixin(DataComponentPatch.class)
public class DataComponentPatchMixin {
    /**
     * Leave out the components mods add to items for players without NeoForge, as Geyser fails on types it doesn't know
     */
    @ModifyReturnValue(method = "createStreamCodec", at = @At("RETURN"))
    private static StreamCodec<RegistryFriendlyByteBuf, DataComponentPatch> leaveOutModded(StreamCodec<RegistryFriendlyByteBuf, DataComponentPatch> codec) {
        return StreamCodec.of(
                (buf, patch) -> codec.encode(buf, buf.getConnectionType().isOther() ? patch.forget(DataComponentPatchMixin::isModded) : patch),
                codec
        );
    }

    @Unique
    private static boolean isModded(DataComponentType<?> type) {
        return !BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type).getNamespace().equals("minecraft");
    }
}
