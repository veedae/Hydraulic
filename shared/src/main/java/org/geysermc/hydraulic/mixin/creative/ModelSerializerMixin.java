package org.geysermc.hydraulic.mixin.creative;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.model.ItemTransform;

import java.util.Map;

@Mixin(targets = "team.unnamed.creative.serialize.minecraft.model.ModelSerializer", remap = false)
public class ModelSerializerMixin {
    @Redirect(
        method = "deserializeFromJson(Lcom/google/gson/JsonElement;Lnet/kyori/adventure/key/Key;Lteam/unnamed/creative/metadata/pack/PackFormat;)Lteam/unnamed/creative/model/Model;",
        at = @At(
            value = "INVOKE",
            target = "Lteam/unnamed/creative/model/ItemTransform$Type;valueOf(Ljava/lang/String;)Lteam/unnamed/creative/model/ItemTransform$Type;"
        )
    )
    private ItemTransform.Type redirectItemTransformTypeValueOf(String name) {
        // Redirect the ItemTransform.Type.valueOf to return null instead of throwing an exception
        // This prevents an item from failing to register when a mod is using old types
        try {
            return ItemTransform.Type.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Redirect(
        method = "deserializeFromJson(Lcom/google/gson/JsonElement;Lnet/kyori/adventure/key/Key;Lteam/unnamed/creative/metadata/pack/PackFormat;)Lteam/unnamed/creative/model/Model;",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"
        )
    )
    private Object redirectDisplayMapPut(Map instance, Object k, Object v) {
        // If the type is null, we skip adding it to the map
        if (k == null) {
            return null;
        }

        return instance.put(k, v);
    }

    /**
     * Minecraft never culls a face with an unknown cullface, but creative would leave the whole face out.
     */
    @WrapOperation(
        method = "readElement",
        at = @At(
            value = "INVOKE",
            target = "Lteam/unnamed/creative/base/CubeFace;valueOf(Ljava/lang/String;)Lteam/unnamed/creative/base/CubeFace;",
            ordinal = 1
        )
    )
    private static CubeFace ignoreUnknownCullFace(String name, Operation<CubeFace> original) {
        try {
            return original.call(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
