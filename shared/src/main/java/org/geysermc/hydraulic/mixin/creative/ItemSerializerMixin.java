package org.geysermc.hydraulic.mixin.creative;

import com.google.gson.JsonElement;
import org.geysermc.hydraulic.item.ItemModelFallbacks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import team.unnamed.creative.serialize.minecraft.item.ItemSerializer;

@Mixin(value = ItemSerializer.class, remap = false)
public class ItemSerializerMixin {
    /**
     * Creative only knows vanilla's item models, and would drop the whole item when a mod adds its own type to one
     */
    @ModifyVariable(method = "deserializeItemModel", at = @At("HEAD"), argsOnly = true)
    private JsonElement replaceModdedModels(JsonElement model) {
        return ItemModelFallbacks.vanilla(model.getAsJsonObject());
    }
}
