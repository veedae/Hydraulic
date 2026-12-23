package org.geysermc.hydraulic.mixin.creative;

import com.google.gson.JsonElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import team.unnamed.creative.metadata.pack.FormatVersion;
import team.unnamed.creative.serialize.minecraft.base.PackFormatSerializer;

@Mixin(targets = "team.unnamed.creative.serialize.minecraft.metadata.PackMetaCodec", remap = false)
public class PackMetaCodecMixin {
    /**
     * Read a max_format without a minor version as every minor version of it, like the game does
     * Creative reads 121 as 121.0, which throws when the min_format is 121.1
     */
    @Redirect(
        method = "read(Lcom/google/gson/JsonObject;)Lteam/unnamed/creative/metadata/pack/PackMeta;",
        at = @At(
            value = "INVOKE",
            target = "Lteam/unnamed/creative/serialize/minecraft/base/PackFormatSerializer;deserializeFormat(Lcom/google/gson/JsonElement;)Lteam/unnamed/creative/metadata/pack/FormatVersion;",
            ordinal = 1
        )
    )
    private FormatVersion deserializeMaxFormat(JsonElement maxFormat) {
        FormatVersion version = PackFormatSerializer.deserializeFormat(maxFormat);
        return maxFormat.isJsonPrimitive() ? FormatVersion.of(version.major(), Integer.MAX_VALUE) : version;
    }
}
