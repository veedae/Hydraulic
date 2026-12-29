package org.geysermc.hydraulic.particle.client;

/**
 * Takes the place of the client's {@code TextureAtlasSprite} in the code of particles. The textures of a particle are
 * put next to each other on Bedrock, so horizontal positions are given in textures from the first one.
 *
 * @param index which of the particle's textures this is
 */
public record ParticleSprite(int index) {
    public float getU0() {
        return this.index;
    }

    public float getU1() {
        return this.index + 1;
    }

    public float getU(float offset) {
        return this.index + offset;
    }

    public float getV0() {
        return 0;
    }

    public float getV1() {
        return 1;
    }

    public float getV(float offset) {
        return offset;
    }
}
