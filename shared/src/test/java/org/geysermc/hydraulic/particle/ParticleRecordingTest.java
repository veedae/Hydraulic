package org.geysermc.hydraulic.particle;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.particle.client.ParticleFactories;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParticleRecordingTest {
    private static final Vec3 POSITION = new Vec3(1000, 64, -1000);

    private final ParticleFactories factories = new ParticleFactories(ParticleRecordingTest::classFile);

    @Test
    void followsMovementAndTextures() throws ReflectiveOperationException {
        Value provider = new Value.Lambda("create", "()Lnet/minecraft/client/particle/ParticleResources$SpriteParticleRegistration;",
                name(RisingParticle.Provider.class), "<init>", "(Lnet/minecraft/client/particle/SpriteSet;)V", false, List.of());
        ParticleRecording recording = this.record(provider, 4, new Vec3(0, 0.5, 0));

        assertEquals(ParticleFacing.CAMERA, recording.facing());
        assertTrue(recording.glowing());
        assertEquals(1, recording.seconds(), 0.06f);

        float[] height = recording.points().get(ParticleChannel.Y);
        assertEquals(0, height[0], 1e-3f);
        assertEquals(10, height[ParticleChannel.POINTS - 1], 0.6f);
        assertArrayEquals(new float[ParticleChannel.POINTS], recording.points().get(ParticleChannel.X), 1e-3f);

        float[] texture = recording.points().get(ParticleChannel.TEXTURE);
        assertEquals(0, texture[0]);
        assertEquals(3, texture[ParticleChannel.POINTS - 1]);
        assertTrue(recording.points().get(ParticleChannel.ALPHA)[ParticleChannel.POINTS - 1] < 0.6f);
    }

    @Test
    void tellsWhichWayItIsTurned() throws ReflectiveOperationException {
        Value provider = new Value.Constructed(name(FlatParticle.Provider.class), List.of());
        ParticleRecording recording = this.record(provider, 1, Vec3.ZERO);

        assertEquals(ParticleFacing.FIXED, recording.facing());
        assertFalse(recording.glowing());
        assertEquals(1, recording.direction().y, 1e-3f);
        assertEquals("{\"name\":\"variable.lifetime\",\"value\":{\"type\":\"float\",\"value\":0.2}}",
                recording.variables().get(0).toString());
    }

    @Test
    void runsVanillaProviders() throws ReflectiveOperationException {
        Value provider = new Value.Lambda("create", "()Lnet/minecraft/client/particle/ParticleResources$SpriteParticleRegistration;",
                "net/minecraft/client/particle/EndRodParticle$Provider", "<init>", "(Lnet/minecraft/client/particle/SpriteSet;)V", false, List.of());
        ParticleRecording recording = this.record(provider, 8, new Vec3(0.1, 0, 0));
        assertTrue(recording.points().get(ParticleChannel.X)[ParticleChannel.POINTS - 1] > 0.5f);
        assertEquals(7, recording.points().get(ParticleChannel.TEXTURE)[ParticleChannel.POINTS - 1]);
    }

    private ParticleRecording record(Value provider, int textures, Vec3 velocity) throws ReflectiveOperationException {
        return ParticleRecording.of(this.factories.create(provider, textures).create(null, null, POSITION, velocity, RandomSource.create()), POSITION);
    }

    private static byte[] classFile(String name) {
        try (InputStream stream = ParticleRecordingTest.class.getClassLoader().getResourceAsStream(name + ".class")) {
            return stream == null ? null : stream.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String name(Class<?> type) {
        return type.getName().replace('.', '/');
    }

    static class RisingParticle extends SimpleAnimatedParticle {
        RisingParticle(ClientLevel level, double x, double y, double z, double speed, SpriteSet sprites) {
            super(level, x, y, z, sprites, 0);
            this.hasPhysics = false;
            this.friction = 1;
            this.lifetime = 20;
            this.yd = speed;
        }

        record Provider(SpriteSet sprites) implements ParticleProvider<ParticleOptions> {
            @Override
            public Particle createParticle(ParticleOptions options, ClientLevel level, double x, double y, double z,
                                           double xAux, double yAux, double zAux, RandomSource random) {
                return new RisingParticle(level, x, y, z, yAux, this.sprites);
            }
        }
    }

    static class FlatParticle extends SingleQuadParticle {
        // Needs the game's rendering code
        private static final Layer LAYER = new Layer(true, TextureAtlas.LOCATION_PARTICLES, RenderPipelines.TRANSLUCENT_PARTICLE);

        FlatParticle(ClientLevel level, double x, double y, double z) {
            super(level, x, y, z, null);
            this.hasPhysics = false;
            this.lifetime = 3;
        }

        @Override
        public void extract(@NotNull QuadParticleRenderState state, @NotNull Camera camera, float partialTick) {
            this.extractRotatedQuad(state, camera, new Quaternionf().rotationX((float) -Math.PI / 2), partialTick);
        }

        @Override
        protected float getU0() {
            return 0;
        }

        @Override
        protected float getU1() {
            return 1;
        }

        @Override
        protected float getV0() {
            return 0;
        }

        @Override
        protected float getV1() {
            return 1;
        }

        @Override
        protected int getLightCoords(float partialTick) {
            return 0;
        }

        @Override
        @NotNull
        protected Layer getLayer() {
            return LAYER;
        }

        static class Provider implements ParticleProvider<ParticleOptions> {
            @Override
            public Particle createParticle(ParticleOptions options, ClientLevel level, double x, double y, double z,
                                           double xAux, double yAux, double zAux, RandomSource random) {
                return new FlatParticle(level, x, y, z);
            }
        }
    }
}
