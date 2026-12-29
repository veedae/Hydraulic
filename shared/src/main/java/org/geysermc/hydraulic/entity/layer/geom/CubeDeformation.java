package org.geysermc.hydraulic.entity.layer.geom;

/**
 * How much a cube grows on each side.
 */
public record CubeDeformation(float growX, float growY, float growZ) {
    public static final CubeDeformation NONE = new CubeDeformation(0f);

    public CubeDeformation(float grow) {
        this(grow, grow, grow);
    }

    public CubeDeformation extend(float grow) {
        return this.extend(grow, grow, grow);
    }

    public CubeDeformation extend(float growX, float growY, float growZ) {
        return new CubeDeformation(this.growX + growX, this.growY + growY, this.growZ + growZ);
    }
}
