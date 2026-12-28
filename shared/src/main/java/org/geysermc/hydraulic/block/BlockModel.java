package org.geysermc.hydraulic.block;

import net.kyori.adventure.key.Key;
import org.geysermc.pack.converter.type.model.ModelStitcher;
import org.geysermc.pack.converter.util.LogListener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.model.ModelTexture;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A Java block model, with everything it inherits from its parents.
 *
 * @param key the key of the model
 * @param elementsKey the key of the model that defines the elements, which many models inherit from the same parent
 * @param elements the elements, prepared for Bedrock by {@link ElementBaker#prepare}
 * @param textures the texture in each slot, which can be references to other slots
 * @param ambientOcclusion whether the model uses ambient occlusion
 */
public record BlockModel(
        @NotNull Key key,
        @NotNull Key elementsKey,
        @NotNull List<Element> elements,
        @NotNull Map<String, ModelTexture> textures,
        boolean ambientOcclusion
) {
    public static final String PARTICLE = "particle";

    /**
     * The cube that is shown for models that don't exist, which has no textures.
     */
    public static final BlockModel MISSING = missing();

    /**
     * Resolves a model.
     *
     * @param provider the provider for the model's parents
     * @param model the model
     * @param logListener the log listener
     * @return the resolved model
     */
    @NotNull
    public static BlockModel of(@NotNull ModelStitcher.Provider provider, @NotNull Model model, @NotNull LogListener logListener) {
        Model stitched = new ModelStitcher(provider, model, logListener).stitch();

        Model current = model;
        Model elementsModel = model.elements().isEmpty() ? null : model;
        boolean ambientOcclusion = model.ambientOcclusion();
        while (current.parent() != null && (current = provider.model(current.parent())) != null) {
            // Stitching only keeps the ambient occlusion of the model itself
            ambientOcclusion &= current.ambientOcclusion();
            if (elementsModel == null && !current.elements().isEmpty()) {
                elementsModel = current;
            }
        }

        Map<String, ModelTexture> textures = new HashMap<>(stitched.textures().variables());
        List<ModelTexture> layers = stitched.textures().layers();
        for (int i = 0; i < layers.size(); i++) {
            textures.put("layer" + i, layers.get(i));
        }

        if (stitched.textures().particle() != null) {
            textures.put(PARTICLE, stitched.textures().particle());
        }

        return new BlockModel(
                model.key(),
                elementsModel == null ? model.key() : elementsModel.key(),
                ElementBaker.prepare(stitched.elements()),
                textures,
                ambientOcclusion
        );
    }

    /**
     * Gets the texture in a slot, following references to other slots.
     *
     * @param slot the slot
     * @return the texture, or null if there is none
     */
    @Nullable
    public ModelTexture texture(@NotNull String slot) {
        Set<String> visited = new HashSet<>();
        ModelTexture texture = this.textures.get(slot);
        while (texture != null && texture.reference() != null) {
            if (!visited.add(texture.reference())) {
                return null;
            }

            texture = this.textures.get(texture.reference());
        }

        return texture;
    }

    private static BlockModel missing() {
        Key key = Key.key("builtin/missing");
        Map<CubeFace, ElementFace> faces = new EnumMap<>(CubeFace.class);
        for (CubeFace face : CubeFace.values()) {
            faces.put(face, ElementFace.face().texture("#" + PARTICLE).build());
        }

        Element cube = Element.element().from(Vector3Float.ZERO).to(new Vector3Float(16, 16, 16)).faces(faces).build();
        return new BlockModel(key, key, ElementBaker.prepare(List.of(cube)), Map.of(), true);
    }

    // Models are only resolved once, and comparing all of their elements is slow
    @Override
    public boolean equals(Object obj) {
        return obj instanceof BlockModel other && this.key.equals(other.key);
    }

    @Override
    public int hashCode() {
        return this.key.hashCode();
    }
}
