package org.geysermc.hydraulic.mixin.geyser;

import com.llamalad7.mixinextras.sugar.Local;
import io.netty.buffer.ByteBuf;
import org.geysermc.hydraulic.component.ModdedComponentType;
import org.geysermc.mcprotocollib.protocol.data.game.item.component.DataComponentType;
import org.geysermc.mcprotocollib.protocol.data.game.item.component.DataComponentTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DataComponentTypes.class, remap = false)
public class DataComponentTypesMixin {
    /**
     * Read the components mods add to items instead of throwing, which would drop everything else in the packet
     */
    @Inject(method = "read", at = @At(value = "NEW", target = "java/lang/IllegalArgumentException"), cancellable = true)
    private static void readModded(ByteBuf in, CallbackInfoReturnable<DataComponentType<?>> callback, @Local int id) {
        fromModded(id, callback);
    }

    @Inject(method = "from", at = @At("HEAD"), cancellable = true)
    private static void fromModded(int id, CallbackInfoReturnable<DataComponentType<?>> callback) {
        ModdedComponentType type = ModdedComponentType.of(id);
        if (type != null) {
            callback.setReturnValue(type);
        }
    }
}
