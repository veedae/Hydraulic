package org.geysermc.hydraulic.particle.client;

import org.jetbrains.annotations.NotNull;

/**
 * A particle of vanilla's or a mod's own class, as loaded by {@link ParticleClassLoader}.
 */
public interface ClientParticle {
    /**
     * Moves the particle on by a tick.
     */
    void tick();

    /**
     * Checks whether the particle is still shown.
     *
     * @return whether it is
     */
    boolean isAlive();

    /**
     * Draws the particle.
     *
     * @param quads what to draw to
     * @param camera where it is seen from
     * @param partialTick how much of the current tick has passed
     */
    void extract(@NotNull ParticleQuads quads, @NotNull ParticleCamera camera, float partialTick);
}
