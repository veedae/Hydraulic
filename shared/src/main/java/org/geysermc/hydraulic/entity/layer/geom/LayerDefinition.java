package org.geysermc.hydraulic.entity.layer.geom;

import org.geysermc.hydraulic.entity.JavaEntityModel;

/**
 * The parts of a model, with the size of the texture they are drawn with.
 */
public record LayerDefinition(MeshDefinition mesh, int textureWidth, int textureHeight) {

    public static LayerDefinition create(MeshDefinition mesh, int textureWidth, int textureHeight) {
        return new LayerDefinition(mesh, textureWidth, textureHeight);
    }

    public LayerDefinition apply(MeshTransformer transformer) {
        return create(transformer.apply(this.mesh), this.textureWidth, this.textureHeight);
    }

    /**
     * Gets the model this defines.
     *
     * @param namespace the namespace of the model's layer location
     * @param path the path of the model's layer location
     * @param layer the layer's name
     * @return the model
     */
    public JavaEntityModel build(String namespace, String path, String layer) {
        PartDefinition root = this.mesh.getRoot();
        return new JavaEntityModel(namespace, path, layer, this.textureWidth, this.textureHeight, root.build(), root.pose().xScale());
    }
}
