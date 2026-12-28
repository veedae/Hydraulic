package org.geysermc.hydraulic.mixin.creative;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import team.unnamed.creative.metadata.Metadata;
import team.unnamed.creative.serialize.minecraft.metadata.MetadataSerializer;

@Mixin(value = MetadataSerializer.class, remap = false)
public class MetadataSerializerMixin {
    @Unique
    private static final Logger LOGGER = LoggerFactory.getLogger("MetadataSerializerMixin");

    /**
     * Treat metadata that isn't a JSON object (e.g. as it failed to parse) as empty, like the game does
     */
    @Inject(
        method = "readFromTree(Lcom/google/gson/JsonElement;)Lteam/unnamed/creative/metadata/Metadata;",
        at = @At("HEAD"),
        cancellable = true
    )
    private void ignoreInvalidMetadata(JsonElement element, CallbackInfoReturnable<Metadata> cir) {
        if (!(element instanceof JsonObject)) {
            cir.setReturnValue(Metadata.empty());
        }
    }

    /**
     * Skip any metadata section that can't be read, so it won't cause the entire resource pack to fail loading
     * E.g. a pack.mcmeta with a min_format newer than its max_format
     */
    @WrapOperation(
        method = "readFromTree(Lcom/google/gson/JsonElement;)Lteam/unnamed/creative/metadata/Metadata;",
        at = @At(
            value = "INVOKE",
            target = "Lteam/unnamed/creative/serialize/minecraft/metadata/MetadataSerializer;deserializeAndAdd(Lteam/unnamed/creative/metadata/Metadata$Builder;Lteam/unnamed/creative/serialize/minecraft/metadata/MetadataPartCodec;Lcom/google/gson/JsonObject;)V"
        )
    )
    private void skipUnreadableSection(MetadataSerializer instance, Metadata.Builder builder, @Coerce Object codec, JsonObject node, Operation<Void> original, @Local(name = "partName") String partName) {
        try {
            original.call(instance, builder, codec, node);
        } catch (Exception e) {
            LOGGER.warn("Ignoring unreadable metadata section {}: {}", partName, e.getMessage());
        }
    }
}
