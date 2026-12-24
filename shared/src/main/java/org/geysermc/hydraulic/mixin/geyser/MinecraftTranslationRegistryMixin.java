package org.geysermc.hydraulic.mixin.geyser;

import net.minecraft.locale.Language;
import org.geysermc.geyser.text.MinecraftTranslationRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Lets Geyser translate the text mods add, which would otherwise show as its translation key.
 */
@Mixin(value = MinecraftTranslationRegistry.class, remap = false)
public class MinecraftTranslationRegistryMixin {
    @ModifyVariable(method = "translate(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/text/MessageFormat;", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private String hydraulic$useServerLanguage(String fallback, String key) {
        // Libraries like Server Translations API send the key itself as the fallback of texts they don't know
        return fallback == null || fallback.equals(key) ? Language.getInstance().getOrDefault(key, fallback) : fallback;
    }
}
