package org.geysermc.hydraulic.item;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.kyori.adventure.key.Key;
import org.jetbrains.annotations.NotNull;

/**
 * Replaces the parts of an item model only the mod's own client code can draw with the closest vanilla ones,
 * so the item still has a model to convert.
 */
public final class ItemModelFallbacks {
    // Where models hold the ones they pick from or draw, closest to how the item usually looks first
    private static final String[] NESTED_MODELS = { "fallback", "on_false", "model", "base", "models", "cases", "entries" };

    private ItemModelFallbacks() {
    }

    /**
     * Gets the closest vanilla model to an item model.
     *
     * @param model the item model, as in an item definition
     * @return the same model if it only uses vanilla features
     */
    @NotNull
    public static JsonObject vanilla(@NotNull JsonObject model) {
        if (isModded(model, "type") || isModded(model, "property")) {
            return nestedModel(model);
        }

        // Special models are drawn by a renderer, and only use their base for how to hold the item
        if (model.get("model") instanceof JsonObject renderer && (isModded(renderer, "type") || isModded(renderer, "kind"))) {
            return reference(model.get("base"));
        }

        if (model.get("tints") instanceof JsonArray tints) {
            for (int i = 0; i < tints.size(); i++) {
                if (isModded(tints.get(i).getAsJsonObject(), "type")) {
                    tints.set(i, untinted());
                }
            }
        }
        return model;
    }

    /**
     * Gets the closest model in an item model that can't be used itself.
     *
     * @param model the item model, as in an item definition
     * @return the nested model, or an empty one if there is none
     */
    @NotNull
    public static JsonObject nestedModel(@NotNull JsonObject model) {
        for (String name : NESTED_MODELS) {
            JsonElement nested = model.get(name);
            if (nested instanceof JsonArray list && !list.isEmpty()) {
                nested = list.get(0);
            }
            // Cases and entries wrap their model
            if (nested instanceof JsonObject wrapper && wrapper.get("model") instanceof JsonObject wrapped && !wrapper.has("type")) {
                nested = wrapped;
            }

            if (nested instanceof JsonPrimitive) {
                return reference(nested);
            } else if (nested instanceof JsonObject object && object.has("type")) {
                return vanilla(object);
            }
        }

        JsonObject empty = new JsonObject();
        empty.addProperty("type", "minecraft:empty");
        return empty;
    }

    private static boolean isModded(JsonObject object, String field) {
        return object.has(field) && !Key.key(object.get(field).getAsString()).namespace().equals(Key.MINECRAFT_NAMESPACE);
    }

    private static JsonObject reference(JsonElement model) {
        JsonObject reference = new JsonObject();
        reference.addProperty("type", "minecraft:model");
        reference.add("model", model);
        return reference;
    }

    private static JsonObject untinted() {
        JsonObject tint = new JsonObject();
        tint.addProperty("type", "minecraft:constant");
        tint.addProperty("value", 0xFFFFFF);
        return tint;
    }
}
