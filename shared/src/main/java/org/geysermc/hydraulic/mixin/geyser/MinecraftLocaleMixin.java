package org.geysermc.hydraulic.mixin.geyser;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.geysermc.geyser.text.MinecraftLocale;
import org.geysermc.hydraulic.util.ModTranslations;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Translates the text of mods, as Geyser only has the translations of vanilla.
 */
@Mixin(value = MinecraftLocale.class, remap = false)
public class MinecraftLocaleMixin {

    @ModifyReturnValue(method = "getLocaleStringIfPresent", at = @At("RETURN"))
    private static String translateMods(String translated, String key, String locale) {
        return translated == null ? ModTranslations.get(key, locale) : translated;
    }
}
