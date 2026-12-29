package org.geysermc.hydraulic.particle.client;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Takes the place of the client's {@code Camera} in the code of particles, which are drawn relative to it. It isn't
 * turned along any axis, so that a particle turned towards the camera can be told apart from one that always faces the
 * same way.
 *
 * @param position where the camera is
 */
public record ParticleCamera(@NotNull Vec3 position) {
    private static final float YAW = 0.7f;
    private static final float PITCH = 0.4f;

    /**
     * Gets which way the camera is turned.
     *
     * @return the rotation
     */
    @NotNull
    public Quaternionf rotation() {
        return new Quaternionf().rotationYXZ(YAW, PITCH, 0);
    }

    /**
     * Gets which way the camera looks.
     *
     * @return the direction
     */
    @NotNull
    public Vector3fc forwardVector() {
        return new Vector3f(0, 0, -1).rotate(this.rotation());
    }

    /**
     * Gets which way is up for the camera.
     *
     * @return the direction
     */
    @NotNull
    public Vector3fc upVector() {
        return new Vector3f(0, 1, 0).rotate(this.rotation());
    }

    /**
     * Gets which way is left for the camera.
     *
     * @return the direction
     */
    @NotNull
    public Vector3fc leftVector() {
        return new Vector3f(-1, 0, 0).rotate(this.rotation());
    }
}
