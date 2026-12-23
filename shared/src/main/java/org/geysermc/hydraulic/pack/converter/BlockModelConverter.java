package org.geysermc.hydraulic.pack.converter;

import net.kyori.adventure.key.Key;
import org.geysermc.hydraulic.block.DefaultUvs;
import org.geysermc.hydraulic.block.UvLockBaker;
import org.geysermc.hydraulic.util.GeoUtil;
import org.geysermc.pack.converter.pipeline.AssetExtractor;
import org.geysermc.pack.converter.pipeline.ExtractionContext;
import org.geysermc.pack.converter.type.model.ModelStitcher;
import team.unnamed.creative.ResourcePack;
import team.unnamed.creative.blockstate.Variant;
import team.unnamed.creative.model.Model;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Extracts the models that blocks get their elements from, with a baked model for every uvlocked rotation.
 *
 * @see GeoUtil#elementsSource
 * @see UvLockBaker
 */
public class BlockModelConverter implements AssetExtractor<Model> {
    private final ModelStitcher.Provider modelProvider;

    public BlockModelConverter(ModelStitcher.Provider modelProvider) {
        this.modelProvider = modelProvider;
    }

    @Override
    public Collection<Model> extract(ResourcePack pack, ExtractionContext context) {
        List<Variant> variants = pack.blockStates().stream()
                .flatMap(state -> state.variants().values().stream())
                .flatMap(multiVariant -> multiVariant.variants().stream())
                .toList();

        Map<Key, Model> models = new HashMap<>();
        for (Variant variant : variants) {
            Model model = this.modelProvider.model(variant.model());
            if (model == null) {
                continue;
            }

            Model source = GeoUtil.elementsSource(model, this.modelProvider);
            models.computeIfAbsent(source.key(), key -> DefaultUvs.fill(source)); // Fill in UVs that are missing and Java would default
            if (UvLockBaker.needsBaking(variant)) {
                models.computeIfAbsent(
                        UvLockBaker.bakedKey(source.key(), variant.x(), variant.y()),
                        key -> UvLockBaker.bake(source, variant.x(), variant.y())
                );
            }
        }

        return models.values();
    }
}
