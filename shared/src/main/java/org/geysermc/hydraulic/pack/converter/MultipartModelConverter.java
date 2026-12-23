package org.geysermc.hydraulic.pack.converter;

import org.geysermc.hydraulic.block.MultipartModel;
import org.geysermc.pack.converter.pipeline.AssetExtractor;
import org.geysermc.pack.converter.pipeline.ExtractionContext;
import org.geysermc.pack.converter.type.model.ModelStitcher;
import team.unnamed.creative.ResourcePack;
import team.unnamed.creative.model.Model;

import java.util.Collection;
import java.util.Objects;

/**
 * Extracts the combined model of every multipart blockstate, see {@link MultipartModel}.
 */
public class MultipartModelConverter implements AssetExtractor<Model> {
    private final ModelStitcher.Provider modelProvider;

    public MultipartModelConverter(ModelStitcher.Provider modelProvider) {
        this.modelProvider = modelProvider;
    }

    @Override
    public Collection<Model> extract(ResourcePack pack, ExtractionContext context) {
        return pack.blockStates().stream()
                .map(state -> MultipartModel.of(state, this.modelProvider, context.logListener()))
                .filter(Objects::nonNull)
                .map(MultipartModel::model)
                .toList();
    }
}
