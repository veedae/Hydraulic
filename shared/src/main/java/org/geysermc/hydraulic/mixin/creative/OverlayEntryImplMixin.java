package org.geysermc.hydraulic.mixin.creative;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.regex.Matcher;

@Mixin(targets = "team.unnamed.creative.metadata.overlays.OverlayEntryImpl", remap = false)
public class OverlayEntryImplMixin {
    /**
     * The game allows more characters in the name of the folder, such as the dots of a version
     */
    @Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Ljava/util/regex/Matcher;matches()Z"))
    private boolean allowAnyDirectory(Matcher matcher) {
        return true;
    }
}
