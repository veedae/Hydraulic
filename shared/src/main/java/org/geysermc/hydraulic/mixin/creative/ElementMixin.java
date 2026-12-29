package org.geysermc.hydraulic.mixin.creative;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Allows elements to be of any size, as some mods lift the limit of the game for their models.
 */
@Mixin(targets = "team.unnamed.creative.model.ElementImpl", remap = false)
public class ElementMixin {
    @Inject(method = "validateBound", at = @At("HEAD"), cancellable = true)
    private void hydraulic$allowAnySize(float value, String axisName, CallbackInfo ci) {
        ci.cancel();
    }
}
