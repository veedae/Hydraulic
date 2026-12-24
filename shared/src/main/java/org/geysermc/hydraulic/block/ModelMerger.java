package org.geysermc.hydraulic.block;

import net.kyori.adventure.key.Key;
import org.jetbrains.annotations.NotNull;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.model.ModelTexture;
import team.unnamed.creative.model.ModelTextures;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Merges the elements of several models into one.
 */
final class ModelMerger {
    private final List<Element> elements = new ArrayList<>();
    // Texture -> slot, as models can use the same slot for different textures
    private final Map<String, String> slots = new HashMap<>();
    private String particle;

    /**
     * Adds elements that use the textures of a model.
     *
     * @param model the stitched model
     * @param elements the elements to add
     */
    void add(@NotNull Model model, @NotNull List<Element> elements) {
        Map<String, String> textures = BlockPackModule.createMaterial(model).textures();
        if (this.particle == null) {
            this.particle = textures.get("particle");
        }
        elements.forEach(element -> this.elements.add(this.withSlots(element, textures)));
    }

    /**
     * Creates a model with everything that was added.
     *
     * @param key the key of the model
     * @return the model
     */
    @NotNull
    Model merge(@NotNull Key key) {
        Map<String, ModelTexture> variables = new HashMap<>();
        this.slots.forEach((texture, slot) -> variables.put(slot, ModelTexture.ofKey(Key.key(texture))));
        ModelTextures textures = ModelTextures.of(List.of(), this.particle == null ? null : ModelTexture.ofKey(Key.key(this.particle)), variables);
        return Model.model().key(key).textures(textures).elements(this.elements).build();
    }

    private Element withSlots(Element element, Map<String, String> textures) {
        Map<CubeFace, ElementFace> faces = new EnumMap<>(CubeFace.class);
        element.faces().forEach((direction, face) -> {
            String texture = textures.get(face.texture().replace("#", ""));
            if (texture != null) {
                String slot = this.slots.computeIfAbsent(texture, key -> "texture" + this.slots.size());
                faces.put(direction, ElementFace.face(face.uv(), "#" + slot, face.cullFace(), face.rotation(), face.tintIndex()));
            }
        });
        return element.toBuilder().faces(faces).build();
    }
}
