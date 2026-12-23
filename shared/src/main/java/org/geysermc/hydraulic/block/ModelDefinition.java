package org.geysermc.hydraulic.block;

import net.kyori.adventure.key.Key;
import org.geysermc.hydraulic.util.GeoUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.blockstate.Variant;
import team.unnamed.creative.model.Model;

import java.util.List;
import java.util.Map;

/**
 * How a block state looks.
 *
 * @param model the model
 * @param elementsSource the model that defines the elements, see {@link GeoUtil#elementsSource}
 * @param variants the variants a position can pick from
 * @param boneVisibility the visible parts of a multipart model, or {@code null} for other models
 */
public record ModelDefinition(
        @NotNull Model model,
        @NotNull Key elementsSource,
        @NotNull List<Variant> variants,
        @Nullable Map<String, String> boneVisibility
) {

    /**
     * Gets the first variant, which is the one used for geometry and rotation.
     *
     * @return the first variant
     */
    @NotNull
    public Variant variant() {
        return this.variants.getFirst();
    }
}
