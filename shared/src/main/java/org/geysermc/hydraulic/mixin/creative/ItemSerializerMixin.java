package org.geysermc.hydraulic.mixin.creative;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.geysermc.hydraulic.item.ItemModelFallbacks;
import org.spongepowered.asm.mixin.Mixin;
import team.unnamed.creative.item.ItemModel;
import team.unnamed.creative.serialize.minecraft.item.ItemSerializer;

@Mixin(value = ItemSerializer.class, remap = false)
public class ItemSerializerMixin {
    /**
     * Creative only knows vanilla's item models, and would drop the whole item when a mod adds its own type to one
     */
    @WrapMethod(method = "deserializeItemModel")
    private ItemModel replaceModdedModels(JsonElement model, Operation<ItemModel> original) {
        JsonObject vanilla = ItemModelFallbacks.vanilla(model.getAsJsonObject());
        try {
            return original.call(vanilla);
        } catch (IllegalArgumentException e) {
            // Some mods don't use their own namespace
            return original.call(ItemModelFallbacks.nestedModel(vanilla));
        }
    }
}
