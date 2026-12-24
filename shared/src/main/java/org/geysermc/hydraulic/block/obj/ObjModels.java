package org.geysermc.hydraulic.block.obj;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.kyori.adventure.key.Key;
import org.geysermc.hydraulic.HydraulicImpl;
import org.jetbrains.annotations.NotNull;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.model.ModelTexture;
import team.unnamed.creative.model.ModelTextures;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Reads the models that mods have as {@code .obj} files.
 */
public final class ObjModels {
    private static final Set<String> LOADERS = Set.of("neoforge:obj", "forge:obj");

    private ObjModels() {
    }

    /**
     * Adds the elements to a model that has them in an {@code .obj} file.
     *
     * @param model the model
     * @param json the file the model was read from
     * @return the model with the elements, or the same model if it doesn't use an {@code .obj} file
     * @throws IOException if the {@code .obj} file can't be read
     */
    @NotNull
    public static Model load(@NotNull Model model, @NotNull JsonElement json) throws IOException {
        if (!(json instanceof JsonObject object) || !object.has("loader") || !LOADERS.contains(object.get("loader").getAsString())) {
            return model;
        }

        boolean flipV = object.has("flip_v") && object.get("flip_v").getAsBoolean();
        ObjFile file = ObjFile.read(find(Key.key(object.get("model").getAsString())), flipV);
        List<Element> elements = new ArrayList<>();
        ModelTextures.Builder textures = model.textures().toBuilder();
        for (ObjFile.Face face : file.faces()) {
            // The # before the name of a variable is optional
            String texture = face.texture().replace("#", "");
            if (texture.contains("/")) {
                // Elements can only use texture variables
                textures.addVariable(texture, ModelTexture.ofKey(Key.key(texture)));
            }
            elements.addAll(FaceSlicer.slice(face.corners(), "#" + texture));
        }
        return model.toBuilder().textures(textures.build()).elements(elements).build();
    }

    private static Path find(Key key) throws FileNotFoundException {
        String file = "assets/" + key.namespace() + "/" + key.value();
        return HydraulicImpl.instance().allMods().stream()
                .map(mod -> mod.resolveFile(file))
                .filter(Objects::nonNull)
                .findFirst().orElseThrow(() -> new FileNotFoundException(file));
    }
}
