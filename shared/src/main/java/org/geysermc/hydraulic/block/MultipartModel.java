package org.geysermc.hydraulic.block;

import net.kyori.adventure.key.Key;
import net.minecraft.world.level.block.state.BlockState;
import org.geysermc.pack.converter.type.model.ModelStitcher;
import org.geysermc.pack.converter.util.LogListener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.blockstate.Condition;
import team.unnamed.creative.blockstate.Selector;
import team.unnamed.creative.blockstate.Variant;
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
 * Every part of a multipart blockstate in a single model.
 * <p>
 * A Bedrock block can only have one geometry, so instead of one for each combination of parts, states hide the
 * parts they don't use.
 *
 * @param model the model with the elements of every part
 * @param conditions when to show each element of the model
 */
public record MultipartModel(@NotNull Model model, @NotNull List<Condition> conditions) {
    /**
     * Combines the parts of a blockstate.
     *
     * @param blockState the blockstate
     * @param modelProvider the provider to look up the model of each part with
     * @param logListener the listener for problems with the models
     * @return the combined model, or null if the blockstate has no parts with elements
     */
    @Nullable
    public static MultipartModel of(@NotNull team.unnamed.creative.blockstate.BlockState blockState, @NotNull ModelStitcher.Provider modelProvider, @NotNull LogListener logListener) {
        List<Element> elements = new ArrayList<>();
        List<Condition> conditions = new ArrayList<>();
        // Texture -> slot, as parts can use the same slot for different textures
        Map<String, String> slots = new HashMap<>();
        String particle = null;

        for (Selector part : blockState.multipart()) {
            Variant variant = part.variant().variants().getFirst();
            Model model = modelProvider.model(variant.model());
            Model stitched = model == null ? null : new ModelStitcher(modelProvider, model, logListener).stitch();
            if (stitched == null) {
                logListener.warn("Missing model " + variant.model() + " for block " + blockState.key());
                continue;
            }

            Map<String, String> textures = BlockPackModule.createMaterial(stitched).textures();
            if (particle == null) {
                particle = textures.get("particle");
            }

            for (Element element : rotatedElements(stitched, variant)) {
                elements.add(withSlots(element, textures, slots));
                conditions.add(part.condition());
            }
        }

        if (elements.isEmpty()) {
            return null;
        }

        Map<String, ModelTexture> variables = new HashMap<>();
        slots.forEach((texture, slot) -> variables.put(slot, ModelTexture.ofKey(Key.key(texture))));
        ModelTextures textures = ModelTextures.of(List.of(), particle == null ? null : ModelTexture.ofKey(Key.key(particle)), variables);

        Key key = Key.key(blockState.key().namespace(), "block/" + blockState.key().value() + "_multipart");
        return new MultipartModel(Model.model().key(key).textures(textures).elements(elements).build(), conditions);
    }

    /**
     * Gets which bones of the model's geometry a state shows.
     *
     * @param state the block state
     * @return the visibility of each bone, as Molang
     */
    @NotNull
    public Map<String, String> boneVisibility(@NotNull BlockState state) {
        Map<String, String> visibility = new HashMap<>();
        for (int i = 0; i < this.conditions.size(); i++) {
            visibility.put("bone_" + i, StateMatcher.matches(state, this.conditions.get(i)) ? "1" : "0");
        }
        return visibility;
    }

    private static List<Element> rotatedElements(Model model, Variant variant) {
        if (UvLockBaker.needsBaking(variant) && UvLockBaker.canBake(model)) {
            return UvLockBaker.bake(model, variant.x(), variant.y()).elements();
        }
        return RotationBaker.bake(DefaultUvs.fill(model), variant.x(), variant.y());
    }

    private static Element withSlots(Element element, Map<String, String> textures, Map<String, String> slots) {
        Map<CubeFace, ElementFace> faces = new EnumMap<>(CubeFace.class);
        element.faces().forEach((direction, face) -> {
            String texture = textures.get(face.texture().replace("#", ""));
            if (texture != null) {
                String slot = slots.computeIfAbsent(texture, key -> "texture" + slots.size());
                faces.put(direction, ElementFace.face(face.uv(), "#" + slot, face.cullFace(), face.rotation(), face.tintIndex()));
            }
        });
        return element.toBuilder().faces(faces).build();
    }
}
