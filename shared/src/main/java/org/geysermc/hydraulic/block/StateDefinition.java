package org.geysermc.hydraulic.block;

import org.geysermc.pack.converter.type.model.ModelStitcher;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.blockstate.BlockState;

public record StateDefinition(
        @NotNull BlockState state,
        @Nullable MultipartModel multipart,
        @NotNull ModelStitcher.Provider modelProvider
) {
}
