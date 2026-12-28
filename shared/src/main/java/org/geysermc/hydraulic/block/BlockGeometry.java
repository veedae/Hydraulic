package org.geysermc.hydraulic.block;

import org.geysermc.hydraulic.util.GeoUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * The geometry of a block.
 *
 * @param identifier the identifier of the Bedrock geometry
 * @param culling the identifier of the culling rules, or null if there are none
 * @param boneVisibility the Molang conditions for bones that aren't visible in every state
 */
public record BlockGeometry(
        @NotNull String identifier,
        @Nullable String culling,
        @NotNull Map<String, String> boneVisibility
) {
    public static final BlockGeometry EMPTY = new BlockGeometry(GeoUtil.EMPTY_GEOMETRY, null);
    public static final BlockGeometry FULL_CUBE = new BlockGeometry("minecraft:geometry.full_block", null);
    // The full block geometry from vanilla ignores culling rules
    public static final BlockGeometry GLASS_CUBE = new BlockGeometry(GeoUtil.CUBE_GEOMETRY, CullingRules.CUBE);
    public static final BlockGeometry LEAVES_CUBE = new BlockGeometry(GeoUtil.CUBE_GEOMETRY, CullingRules.LEAVES);

    public BlockGeometry(@NotNull String identifier, @Nullable String culling) {
        this(identifier, culling, Map.of());
    }
}
