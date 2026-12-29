package org.geysermc.hydraulic.entity.layer.geom;

import java.util.Map;
import java.util.Set;

/**
 * Turns a mesh into its baby version, which has a small body but a large head.
 */
public record BabyModelTransform(boolean scaleHead, float babyYHeadOffset, float babyZHeadOffset, float babyHeadScale, float babyBodyScale,
                                 float bodyYOffset, Set<String> headParts) implements MeshTransformer {

    public BabyModelTransform(Set<String> headParts) {
        this(false, 5f, 2f, headParts);
    }

    public BabyModelTransform(boolean scaleHead, float babyYHeadOffset, float babyZHeadOffset, Set<String> headParts) {
        this(scaleHead, babyYHeadOffset, babyZHeadOffset, 2f, 2f, 24f, headParts);
    }

    @Override
    public MeshDefinition apply(MeshDefinition mesh) {
        float headScale = this.scaleHead ? 1.5f / this.babyHeadScale : 1f;
        float bodyScale = 1f / this.babyBodyScale;
        MeshDefinition baby = new MeshDefinition();
        for (Map.Entry<String, PartDefinition> part : mesh.getRoot().getChildren()) {
            boolean head = this.headParts.contains(part.getKey());
            baby.getRoot().addOrReplaceChild(part.getKey(), part.getValue().transformed(pose -> head
                    ? pose.translated(0f, this.babyYHeadOffset, this.babyZHeadOffset).scaled(headScale)
                    : pose.translated(0f, this.bodyYOffset, 0f).scaled(bodyScale)));
        }
        return baby;
    }
}
