package org.geysermc.hydraulic.compat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.jetbrains.annotations.NotNull;

/**
 * Traveler's Backpack puts its models together in code, out of a texture and parts that every backpack shares. This
 * uses the part that makes up most of it, which leaves out the sleeping bag and what only some of them have.
 */
public final class TravelersBackpackModels {
    private static final String LOADER = "travelersbackpack:backpack";
    private static final String BASE = "travelersbackpack:block/backpack_base";
    private static final String TEXTURE = "backpackTexture";
    private static final String PARTICLE = "particle";

    private TravelersBackpackModels() {
    }

    /**
     * Turns the model of a backpack into a normal one.
     *
     * @param model the model of any mod
     * @return the model to use instead, which is the same one if it isn't a backpack
     */
    @NotNull
    public static JsonElement adapt(@NotNull JsonElement model) {
        if (!(model instanceof JsonObject backpack) || !(backpack.get("loader") instanceof JsonElement loader)
                || !loader.isJsonPrimitive() || !loader.getAsString().equals(LOADER) || !backpack.has(TEXTURE)) {
            return model;
        }

        JsonObject textures = new JsonObject();
        textures.add("0", backpack.get(TEXTURE));
        if (backpack.has(PARTICLE)) {
            textures.add(PARTICLE, backpack.get(PARTICLE));
        }

        JsonObject adapted = new JsonObject();
        adapted.addProperty("parent", BASE);
        adapted.add("textures", textures);
        return adapted;
    }
}
