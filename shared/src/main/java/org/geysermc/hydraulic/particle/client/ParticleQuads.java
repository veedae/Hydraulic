package org.geysermc.hydraulic.particle.client;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Takes the place of the client's {@code QuadParticleRenderState} in the code of particles, to see what they draw.
 */
public final class ParticleQuads {
    private Quad quad;

    /**
     * Draws a quad. Only the first is kept, as particles with more tend to use them for the back of the same one.
     *
     * @param layer the layer to draw it in
     * @param x the position of its centre, relative to the camera
     * @param y the position of its centre, relative to the camera
     * @param z the position of its centre, relative to the camera
     * @param xRot its rotation
     * @param yRot its rotation
     * @param zRot its rotation
     * @param wRot its rotation
     * @param scale half of its width and height
     * @param u0 the left of the texture
     * @param u1 the right of the texture
     * @param v0 the top of the texture
     * @param v1 the bottom of the texture
     * @param color the colour its texture is multiplied by, as {@code 0xAARRGGBB}
     * @param lightCoords the light it is drawn with
     */
    public void add(@Nullable ParticleLayer layer, float x, float y, float z, float xRot, float yRot, float zRot, float wRot,
                    float scale, float u0, float u1, float v0, float v1, int color, int lightCoords) {
        if (this.quad == null) {
            this.quad = new Quad(new Vector3f(x, y, z), new Quaternionf(xRot, yRot, zRot, wRot).normalize(), scale, u0, color, lightCoords);
        }
    }

    /**
     * Gets what was drawn since the last time.
     *
     * @return the quad, or null if nothing was drawn
     */
    @Nullable
    public Quad take() {
        Quad taken = this.quad;
        this.quad = null;
        return taken;
    }

    /**
     * What a particle looks like at a moment.
     *
     * @param position the position of its centre, relative to the camera
     * @param rotation which way it's turned
     * @param size half of its width and height
     * @param u the left of the texture
     * @param color the colour its texture is multiplied by, as {@code 0xAARRGGBB}
     * @param light the light it is drawn with
     */
    public record Quad(Vector3f position, Quaternionf rotation, float size, float u, int color, int light) {
    }
}
