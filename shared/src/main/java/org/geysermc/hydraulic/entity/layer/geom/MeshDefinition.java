package org.geysermc.hydraulic.entity.layer.geom;

import org.geysermc.hydraulic.entity.JavaEntityModel;

import java.util.List;
import java.util.function.UnaryOperator;

/**
 * The parts of a model.
 */
public final class MeshDefinition {
    private final PartDefinition root;

    public MeshDefinition() {
        this(new PartDefinition(List.of(), PartPose.ZERO));
    }

    private MeshDefinition(PartDefinition root) {
        this.root = root;
    }

    /**
     * Creates the mesh of a model that is already built, so that it can be changed.
     *
     * @param model the model
     * @param deformation how much its cubes grow
     * @return the mesh
     */
    public static MeshDefinition of(JavaEntityModel model, CubeDeformation deformation) {
        MeshDefinition mesh = new MeshDefinition();
        mesh.root.addAll(model.parts(), deformation);
        return mesh.apply(MeshTransformer.scaling(model.scale()));
    }

    public PartDefinition getRoot() {
        return this.root;
    }

    public MeshDefinition transformed(UnaryOperator<PartPose> function) {
        return new MeshDefinition(this.root.transformed(function));
    }

    public MeshDefinition apply(MeshTransformer transformer) {
        return transformer.apply(this);
    }
}
