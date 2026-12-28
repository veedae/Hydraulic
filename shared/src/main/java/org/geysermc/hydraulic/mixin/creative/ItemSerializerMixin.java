package org.geysermc.hydraulic.mixin.creative;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.kyori.adventure.key.Key;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import team.unnamed.creative.item.ItemModel;
import team.unnamed.creative.serialize.minecraft.item.ItemSerializer;

import java.io.IOException;
import java.util.List;

@Mixin(value = ItemSerializer.class, remap = false)
public abstract class ItemSerializerMixin {
    // Where models have the ones they pick from, starting with what's shown if nothing special is going on
    @Unique
    private static final List<String> NESTED_MODELS = List.of("on_false", "fallback", "model", "base", "models", "cases", "entries");

    @Shadow
    public abstract ItemModel deserializeItemModel(JsonElement node) throws IOException;

    /**
     * Mods can add their own item model types and properties, which only work on the client. Use the model
     * that's inside of those, so the item won't be lost entirely.
     */
    @WrapMethod(method = "deserializeItemModel")
    private ItemModel skipUnknownTypes(JsonElement node, Operation<ItemModel> original) throws IOException {
        try {
            return original.call(node);
        } catch (IllegalArgumentException e) {
            ItemModel nested = nestedModel(node.getAsJsonObject());
            if (nested == null) {
                throw e;
            }
            return nested;
        }
    }

    @Unique
    @Nullable
    private ItemModel nestedModel(JsonObject node) throws IOException {
        for (String name : NESTED_MODELS) {
            JsonElement nested = node.get(name);
            if (nested instanceof JsonArray list && !list.isEmpty()) {
                nested = list.get(0);
            }

            if (nested instanceof JsonObject object) {
                // Cases and entries have the model next to when it's used
                return deserializeItemModel(object.get("model") instanceof JsonObject model ? model : object);
            } else if (nested != null && nested.isJsonPrimitive()) {
                return ItemModel.reference(Key.key(nested.getAsString()));
            }
        }

        return null;
    }
}
