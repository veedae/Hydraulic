package org.geysermc.hydraulic.particle.client;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Creates the particles of a type, with the provider a mod registered for it.
 */
public final class ParticleFactory {
    private final Object provider;
    private final Method createParticle;

    ParticleFactory(@NotNull Object provider, @NotNull Method createParticle) {
        this.provider = provider;
        this.createParticle = createParticle;
    }

    /**
     * Creates a particle.
     *
     * @param options the options it was sent with
     * @param level the level it is in
     * @param position where it is
     * @param velocity the velocity it was sent with, which some particles use for something else
     * @param random a source of randomness
     * @return the particle, or null if there is none or it isn't just a texture
     * @throws ReflectiveOperationException if the mod's code fails
     */
    @Nullable
    public ClientParticle create(@NotNull ParticleOptions options, @NotNull Level level, @NotNull Vec3 position, @NotNull Vec3 velocity,
                                 @NotNull RandomSource random) throws ReflectiveOperationException {
        try {
            Object particle = this.createParticle.invoke(this.provider, options, level, position.x, position.y, position.z,
                    velocity.x, velocity.y, velocity.z, random);
            return particle instanceof ClientParticle created ? created : null;
        } catch (InvocationTargetException e) {
            throw new ReflectiveOperationException(e.getCause());
        }
    }
}
