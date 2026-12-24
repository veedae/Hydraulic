package org.geysermc.hydraulic.mixin.creative;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "team.unnamed.creative.model.ElementImpl", remap = false)
public class ElementImplMixin {
    /**
     * Only vanilla's own format has a maximum size. Models are made to fit Bedrock's when they are converted
     */
    @Inject(method = "validate", at = @At("HEAD"), cancellable = true)
    private void allowAnySize(CallbackInfo ci) {
        ci.cancel();
    }
}
