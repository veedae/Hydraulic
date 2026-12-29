package org.geysermc.hydraulic.particle;

import org.jetbrains.annotations.NotNull;

/**
 * Which way a particle is turned.
 */
enum ParticleFacing {
    /** Towards the camera. */
    CAMERA("", "rotate_xyz"),
    /** Towards the camera, but standing upright. */
    UPRIGHT("_upright", "rotate_y"),
    /** Always the same way, such as flat on the ground. */
    FIXED("_fixed", "direction_z");

    private final String suffix;
    private final String cameraMode;

    ParticleFacing(String suffix, String cameraMode) {
        this.suffix = suffix;
        this.cameraMode = cameraMode;
    }

    /**
     * Gets what the names of effects turned this way end with.
     *
     * @return the suffix
     */
    @NotNull
    String suffix() {
        return this.suffix;
    }

    /**
     * Gets what Bedrock calls this.
     *
     * @return the {@code facing_camera_mode}
     */
    @NotNull
    String cameraMode() {
        return this.cameraMode;
    }
}
