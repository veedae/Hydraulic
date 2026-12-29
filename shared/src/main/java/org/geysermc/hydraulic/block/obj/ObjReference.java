package org.geysermc.hydraulic.block.obj;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * Where a model gets its shape from, if that is an OBJ file.
 *
 * @param file the OBJ file
 * @param materials the file with the materials, or null to use the one that the OBJ file refers to
 * @param flipped whether textures are upside down
 */
public record ObjReference(@NotNull Identifier file, @Nullable Identifier materials, boolean flipped) {
    private static final Set<String> LOADERS = Set.of("neoforge:obj", "forge:obj", "porting_lib:obj");

    /**
     * Reads the reference of a model.
     *
     * @param model the JSON of the model
     * @return the reference, or null if the model doesn't use an OBJ file
     */
    @Nullable
    public static ObjReference of(@NotNull JsonElement model) {
        if (!(model instanceof JsonObject object) || !LOADERS.contains(string(object, "loader"))) {
            return null;
        }

        Identifier file = Identifier.tryParse(string(object, "model"));
        String materials = string(object, "mtl_override");
        boolean flipped = object.get("flip_v") instanceof JsonPrimitive flip && flip.getAsBoolean();
        return file == null ? null : new ObjReference(file, materials.isEmpty() ? null : relative(file, materials), flipped);
    }

    /**
     * Gets the location of a file that another one refers to.
     *
     * @param file the file with the reference
     * @param path the path, which is in the same folder unless it has a namespace
     * @return the location, or null if it isn't valid
     */
    @Nullable
    static Identifier relative(@NotNull Identifier file, @NotNull String path) {
        return path.contains(":")
                ? Identifier.tryParse(path)
                : Identifier.tryBuild(file.getNamespace(), file.getPath().substring(0, file.getPath().lastIndexOf('/') + 1) + path);
    }

    private static String string(JsonObject object, String name) {
        return object.get(name) instanceof JsonPrimitive value ? value.getAsString() : "";
    }
}
