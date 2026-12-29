package org.geysermc.hydraulic.entity.layer.geom;

/**
 * Changes a finished mesh, usually to scale it.
 */
@FunctionalInterface
public interface MeshTransformer {
    MeshTransformer IDENTITY = mesh -> mesh;

    static MeshTransformer scaling(float factor) {
        // About the point the model stands on
        float offset = 24.016f * (1f - factor);
        return mesh -> mesh.transformed(pose -> pose.scaled(factor).translated(0f, offset, 0f));
    }

    MeshDefinition apply(MeshDefinition mesh);
}
