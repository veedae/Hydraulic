package org.geysermc.hydraulic.compat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Rewrites models and block states that only the mod's own client code can read in vanilla's format.
 * <p>
 * Every format has a template, in which {@code "$field"} is replaced with that field of the original.
 */
public final class ModelFormats {
    /** Where Fabric's files, NeoForge's models and NeoForge's block states have the name of the format. */
    private static final List<String> NAME_FIELDS = List.of("fabric:type", "loader", "type");
    private static final String PLACEHOLDER = "$";

    private final Map<Identifier, JsonElement> templates = new HashMap<>();

    void add(@NotNull Map<Identifier, JsonElement> templates) {
        templates.forEach(this.templates::putIfAbsent);
    }

    /**
     * Rewrites everything in a file that has a known format.
     *
     * @param json the content of the file
     * @return the content in vanilla's format
     */
    @NotNull
    public JsonElement rewrite(@NotNull JsonElement json) {
        if (json instanceof JsonArray array) {
            array.asList().replaceAll(this::rewrite);
        } else if (json instanceof JsonObject object) {
            JsonElement template = this.template(object);
            if (template != null) {
                return fill(template, object);
            }
            object.asMap().replaceAll((name, value) -> this.rewrite(value));
        }
        return json;
    }

    @Nullable
    private JsonElement template(@NotNull JsonObject model) {
        return NAME_FIELDS.stream()
                .filter(field -> model.has(field) && model.get(field).isJsonPrimitive())
                .map(field -> this.templates.get(Identifier.tryParse(model.get(field).getAsString())))
                .filter(Objects::nonNull)
                .findFirst().orElse(null);
    }

    /**
     * Fills in a template, leaving out what the original doesn't have.
     */
    @Nullable
    private static JsonElement fill(@NotNull JsonElement template, @NotNull JsonObject original) {
        if (template instanceof JsonObject object) {
            JsonObject filled = new JsonObject();
            object.asMap().forEach((name, value) -> {
                JsonElement field = fill(value, original);
                if (field != null) {
                    filled.add(name, field);
                }
            });
            return filled;
        }

        boolean isPlaceholder = template.isJsonPrimitive() && template.getAsString().startsWith(PLACEHOLDER);
        return isPlaceholder ? field(original, template.getAsString().substring(PLACEHOLDER.length())) : template;
    }

    /**
     * Gets a field, which can be inside another one: {@code state.x} is the {@code x} of {@code state}.
     */
    @Nullable
    private static JsonElement field(@NotNull JsonObject object, @NotNull String path) {
        JsonElement value = object;
        for (String name : path.split("\\.")) {
            value = value instanceof JsonObject parent ? parent.get(name) : null;
        }
        return value;
    }
}
