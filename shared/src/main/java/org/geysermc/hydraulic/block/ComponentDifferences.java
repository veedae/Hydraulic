package org.geysermc.hydraulic.block;

import org.geysermc.geyser.api.block.custom.component.CustomBlockComponents;
import org.geysermc.geyser.api.block.custom.component.GeometryComponent;
import org.geysermc.geyser.api.block.custom.component.MaterialInstance;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;

/**
 * Finds the components of a block state that differ from the block itself.
 * <p>
 * Bedrock adds the components of a permutation to those of the block, so anything they share is only needed once.
 * The definitions of many mods don't fit in a packet otherwise.
 */
final class ComponentDifferences {
    /**
     * Gets the components of a block state without the geometry and materials it shares with the block.
     *
     * @param state the components of the block state
     * @param base the components of the block
     * @return the components for the permutation of the state
     */
    @NotNull
    static CustomBlockComponents of(@NotNull CustomBlockComponents state, @NotNull CustomBlockComponents base) {
        CustomBlockComponents.Builder differences = CustomBlockComponents.builder()
                .selectionBox(state.selectionBox())
                .collisionBoxes(state.collisionBoxes())
                .lightEmission(state.lightEmission());
        if (state.transformation() != null) {
            differences.transformation(state.transformation());
        }
        if (!sameGeometry(state.geometry(), base.geometry())) {
            differences.geometry(state.geometry());
        }
        if (!sameMaterials(state.materialInstances(), base.materialInstances())) {
            state.materialInstances().forEach(differences::materialInstance);
        }
        return differences.build();
    }

    private static boolean sameGeometry(@NotNull GeometryComponent first, @Nullable GeometryComponent second) {
        return second != null
                && first.identifier().equals(second.identifier())
                && Objects.equals(first.culling(), second.culling())
                && Objects.equals(first.boneVisibility(), second.boneVisibility());
    }

    private static boolean sameMaterials(@NotNull Map<String, MaterialInstance> first, @NotNull Map<String, MaterialInstance> second) {
        return first.keySet().equals(second.keySet())
                && first.keySet().stream().allMatch(name -> sameMaterial(first.get(name), second.get(name)));
    }

    private static boolean sameMaterial(@NotNull MaterialInstance first, @NotNull MaterialInstance second) {
        return Objects.equals(first.texture(), second.texture())
                && Objects.equals(first.renderMethod(), second.renderMethod())
                && Objects.equals(first.tintMethod(), second.tintMethod())
                && first.ambientOcclusionExponent() == second.ambientOcclusionExponent()
                && first.textureVariation() == second.textureVariation();
    }
}
