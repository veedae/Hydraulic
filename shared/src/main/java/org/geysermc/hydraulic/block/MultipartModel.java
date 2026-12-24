package org.geysermc.hydraulic.block;

import net.kyori.adventure.key.Key;
import net.minecraft.world.level.block.state.BlockState;
import org.geysermc.pack.converter.type.model.ModelStitcher;
import org.geysermc.pack.converter.util.LogListener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.blockstate.Condition;
import team.unnamed.creative.blockstate.Selector;
import team.unnamed.creative.blockstate.Variant;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.Model;

import java.util.ArrayList;
import java.util.Collections;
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
        ModelMerger merger = new ModelMerger();
        List<Condition> conditions = new ArrayList<>();
        for (Selector part : blockState.multipart()) {
            Variant variant = part.variant().variants().getFirst();
            Model model = modelProvider.model(variant.model());
            Model stitched = model == null ? null : new ModelStitcher(modelProvider, model, logListener).stitch();
            if (stitched == null) {
                logListener.warn("Missing model " + variant.model() + " for block " + blockState.key());
                continue;
            }

            List<Element> elements = rotatedElements(stitched, variant);
            merger.add(stitched, elements);
            conditions.addAll(Collections.nCopies(elements.size(), part.condition()));
        }

        if (conditions.isEmpty()) {
            return null;
        }

        Key key = Key.key(blockState.key().namespace(), "block/" + blockState.key().value() + "_multipart");
        return new MultipartModel(merger.merge(key), conditions);
    }

    /**
     * Gets which elements of the model a state shows.
     *
     * @param state the block state
     * @return whether each element is visible
     */
    @NotNull
    public List<Boolean> visibleElements(@NotNull BlockState state) {
        return this.conditions.stream().map(condition -> StateMatcher.matches(state, condition)).toList();
    }

    /**
     * Gets when each bone of the model's geometry is visible.
     *
     * @param visible the visible properties of the block
     * @return the visibility of each bone, as Molang
     */
    @NotNull
    Map<String, String> boneVisibility(@NotNull VisibleProperties visible) {
        Map<Condition, String> molang = new HashMap<>();
        Map<String, String> visibility = new HashMap<>();
        for (int i = 0; i < this.conditions.size(); i++) {
            visibility.put("bone_" + i, molang.computeIfAbsent(this.conditions.get(i),
                    condition -> visible.condition(state -> StateMatcher.matches(state, condition))));
        }
        return visibility;
    }

    private static List<Element> rotatedElements(Model model, Variant variant) {
        if (UvLockBaker.needsBaking(variant) && UvLockBaker.canBake(model)) {
            return UvLockBaker.bake(model, variant.x(), variant.y()).elements();
        }
        return RotationBaker.bake(DefaultUvs.fill(model), variant.x(), variant.y());
    }
}
