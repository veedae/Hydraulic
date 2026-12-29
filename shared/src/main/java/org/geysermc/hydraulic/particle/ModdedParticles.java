package org.geysermc.hydraulic.particle;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket.RandomizationType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.SpawnParticleEffectPacket;
import org.geysermc.geyser.GeyserImpl;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.geyser.util.DimensionUtils;
import org.geysermc.hydraulic.Constants;
import org.geysermc.hydraulic.particle.client.ClientParticle;
import org.geysermc.hydraulic.particle.client.ParticleFactory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shows the particles of mods to Bedrock players. The server lives through what each particle does with the mod's own
 * code, and sends that along.
 */
public final class ModdedParticles {
    private static final Logger LOGGER = LoggerFactory.getLogger(Constants.MOD_NAME);
    // Same as Geyser
    private static final int MAX_PARTICLES = 100;
    // Any more look the same as others, just somewhere else
    private static final int MAX_RECORDINGS = 16;

    private static final Map<ParticleType<?>, ParticleFactory> FACTORIES = new ConcurrentHashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();

    // Every player near a particle is sent the same packet
    private static ClientboundLevelParticlesPacket lastPacket;
    private static List<Effect> lastEffects = List.of();

    private ModdedParticles() {
    }

    /**
     * Sets what creates the particles of a type.
     *
     * @param type the type
     * @param factory what creates its particles
     */
    static void register(@NotNull ParticleType<?> type, @NotNull ParticleFactory factory) {
        FACTORIES.put(type, factory);
    }

    /**
     * Checks whether a particle is from a mod, which means Geyser can't read it.
     *
     * @param particle the particle
     * @return whether it is
     */
    public static boolean isModded(@NotNull ParticleOptions particle) {
        Identifier id = BuiltInRegistries.PARTICLE_TYPE.getKey(particle.getType());
        return id != null && !id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE);
    }

    /**
     * Shows particles to a Bedrock player.
     *
     * @param player the player
     * @param packet the packet with the particles
     */
    public static void show(@NotNull ServerPlayer player, @NotNull ClientboundLevelParticlesPacket packet) {
        ServerLevel level = player.level();
        if (!level.getServer().isSameThread()) {
            level.getServer().execute(() -> show(player, packet));
            return;
        }

        GeyserSession session = GeyserImpl.getInstance().connectionByUuid(player.getUUID());
        if (session == null) {
            return;
        }

        if (packet != lastPacket) {
            lastEffects = effects(level, packet);
            lastPacket = packet;
        }

        List<Effect> effects = lastEffects;
        session.executeInEventLoop(() -> {
            for (Effect effect : effects) {
                SpawnParticleEffectPacket spawn = new SpawnParticleEffectPacket();
                spawn.setIdentifier(effect.identifier());
                spawn.setDimensionId(DimensionUtils.javaToBedrock(session));
                spawn.setPosition(effect.position());
                spawn.setMolangVariablesJson(Optional.of(effect.variables()));
                session.sendUpstreamPacket(spawn);
            }
        });
    }

    private static List<Effect> effects(@NotNull ServerLevel level, @NotNull ClientboundLevelParticlesPacket packet) {
        ParticleFactory factory = FACTORIES.get(packet.particle().getType());
        if (factory == null) {
            return List.of();
        }

        Identifier type = BuiltInRegistries.PARTICLE_TYPE.getKey(packet.particle().getType());
        List<Effect> effects = new ArrayList<>();
        int count = Math.clamp(packet.count(), 1, MAX_PARTICLES);
        for (int i = 0; i < count; i++) {
            Vec3 position = position(packet);
            if (i >= MAX_RECORDINGS) {
                if (effects.isEmpty()) {
                    break;
                }
                effects.add(effects.get(i % effects.size()).at(position));
                continue;
            }

            ParticleRecording recording = record(factory, packet.particle(), level, position, velocity(packet));
            if (recording != null) {
                String identifier = new ParticleEffect(type, recording.facing(), recording.glowing()).identifier();
                effects.add(new Effect(identifier, vector(position), recording.variables().toString()));
            }
        }
        return effects;
    }

    @Nullable
    private static ParticleRecording record(@NotNull ParticleFactory factory, @NotNull ParticleOptions options, @NotNull ServerLevel level,
                                            @NotNull Vec3 position, @NotNull Vec3 velocity) {
        try {
            ClientParticle particle = factory.create(options, level, position, velocity, RANDOM);
            return particle == null ? null : ParticleRecording.of(particle, position);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // It would likely keep failing, for every particle
            FACTORIES.remove(options.getType());
            LOGGER.warn("Could not show the particle {} to Bedrock players", BuiltInRegistries.PARTICLE_TYPE.getKey(options.getType()), e);
            return null;
        }
    }

    // These are the same as on a Java client

    private static Vec3 position(@NotNull ClientboundLevelParticlesPacket packet) {
        Vec3 position = new Vec3(packet.x(), packet.y(), packet.z());
        if (packet.count() == 0) {
            return position;
        }

        return packet.randomizationType().isAlternative()
                ? position.add(RANDOM.nextDouble() * packet.xDist(), RANDOM.nextDouble() * packet.yDist(), RANDOM.nextDouble() * packet.zDist())
                : position.add(RANDOM.nextGaussian() * packet.xDist(), RANDOM.nextGaussian() * packet.yDist(), RANDOM.nextGaussian() * packet.zDist());
    }

    private static Vec3 velocity(@NotNull ClientboundLevelParticlesPacket packet) {
        Vec3 speed = new Vec3(packet.xMaxSpeed(), packet.yMaxSpeed(), packet.zMaxSpeed());
        if (packet.count() == 0) {
            return speed.multiply(packet.xDist(), packet.yDist(), packet.zDist());
        } else if (packet.randomizationType() == RandomizationType.ALTERNATIVE) {
            return speed;
        }

        return packet.randomizationType() == RandomizationType.ALTERNATIVE_WITH_SPEED
                ? speed.multiply(RANDOM.nextDouble(), RANDOM.nextDouble(), RANDOM.nextDouble())
                : speed.multiply(RANDOM.nextGaussian(), RANDOM.nextGaussian(), RANDOM.nextGaussian());
    }

    private static Vector3f vector(@NotNull Vec3 position) {
        return Vector3f.from(position.x, position.y, position.z);
    }

    /**
     * An effect to show on Bedrock.
     *
     * @param identifier the name of the effect
     * @param position where to show it
     * @param variables the variables to show it with
     */
    private record Effect(@NotNull String identifier, @NotNull Vector3f position, @NotNull String variables) {
        private Effect at(@NotNull Vec3 other) {
            return new Effect(this.identifier, vector(other), this.variables);
        }
    }
}
