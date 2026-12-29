package org.geysermc.hydraulic.entity.layer.geom;

import org.geysermc.hydraulic.entity.JavaEntityModel;

/**
 * Where a part sits, how it is rotated and how much it is scaled, relative to its parent.
 */
public record PartPose(float x, float y, float z, float xRot, float yRot, float zRot, float xScale, float yScale, float zScale) {
    public static final PartPose ZERO = offset(0f, 0f, 0f);

    public static PartPose offset(float x, float y, float z) {
        return offsetAndRotation(x, y, z, 0f, 0f, 0f);
    }

    public static PartPose rotation(float x, float y, float z) {
        return offsetAndRotation(0f, 0f, 0f, x, y, z);
    }

    public static PartPose offsetAndRotation(float x, float y, float z, float xRot, float yRot, float zRot) {
        return new PartPose(x, y, z, xRot, yRot, zRot, 1f, 1f, 1f);
    }

    public PartPose translated(float x, float y, float z) {
        return new PartPose(this.x + x, this.y + y, this.z + z, this.xRot, this.yRot, this.zRot, this.xScale, this.yScale, this.zScale);
    }

    public PartPose withScale(float scale) {
        return new PartPose(this.x, this.y, this.z, this.xRot, this.yRot, this.zRot, scale, scale, scale);
    }

    public PartPose scaled(float factor) {
        return this.scaled(factor, factor, factor);
    }

    public PartPose scaled(float x, float y, float z) {
        return new PartPose(this.x * x, this.y * y, this.z * z, this.xRot, this.yRot, this.zRot, this.xScale * x, this.yScale * y, this.zScale * z);
    }

    static PartPose of(JavaEntityModel.Pose pose) {
        return offsetAndRotation(pose.x(), pose.y(), pose.z(), pose.xRot(), pose.yRot(), pose.zRot()).withScale(pose.scale());
    }

    JavaEntityModel.Pose build() {
        return new JavaEntityModel.Pose(this.x, this.y, this.z, this.xRot, this.yRot, this.zRot, this.xScale);
    }
}
