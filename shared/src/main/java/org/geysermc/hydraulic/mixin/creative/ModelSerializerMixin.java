package org.geysermc.hydraulic.mixin.creative;

import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.geysermc.hydraulic.block.obj.ExtendedModel;
import org.geysermc.hydraulic.block.obj.ObjReference;
import org.geysermc.hydraulic.compat.TravelersBackpackModels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.model.ItemTransform;
import team.unnamed.creative.model.Model;

import java.util.Map;

@Mixin(targets = "team.unnamed.creative.serialize.minecraft.model.ModelSerializer", remap = false)
public class ModelSerializerMixin {
    @ModifyVariable(
        method = "deserializeFromJson(Lcom/google/gson/JsonElement;Lnet/kyori/adventure/key/Key;Lteam/unnamed/creative/metadata/pack/PackFormat;)Lteam/unnamed/creative/model/Model;",
        at = @At("HEAD"),
        argsOnly = true
    )
    private JsonElement adaptModel(JsonElement model) {
        return TravelersBackpackModels.adapt(model);
    }

    /**
     * Keeps where models that aren't made out of cubes get their shape from.
     */
    @ModifyReturnValue(
        method = "deserializeFromJson(Lcom/google/gson/JsonElement;Lnet/kyori/adventure/key/Key;Lteam/unnamed/creative/metadata/pack/PackFormat;)Lteam/unnamed/creative/model/Model;",
        at = @At("RETURN")
    )
    private Model keepObjReference(Model model, @Local(argsOnly = true) JsonElement json) {
        ((ExtendedModel) model).hydraulic$setObj(ObjReference.of(json));
        return model;
    }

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
     * Read texture layers like any other texture, as creative loses the number of the layer.
     * That matters when a model only sets some of them, e.g. as its parent has the others.
     */
    @WrapOperation(
        method = "readTextureField",
        at = @At(value = "INVOKE", target = "Ljava/lang/String;startsWith(Ljava/lang/String;)Z")
    )
    private static boolean keepLayerNames(String key, String prefix, Operation<Boolean> original) {
        return false;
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
