package org.geysermc.hydraulic.particle;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.geysermc.hydraulic.particle.client.ClientParticle;
import org.geysermc.hydraulic.particle.client.ParticleCamera;
import org.geysermc.hydraulic.particle.client.ParticleQuads;
import org.geysermc.hydraulic.particle.client.ParticleQuads.Quad;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * What a particle looks like from when it appears until it's gone.
 *
 * @param facing which way it is turned
 * @param glowing whether it is as bright as possible, instead of being lit by the world
 * @param direction which way it looks, if that is always the same
 * @param seconds how long it is there for
 * @param points the points of each curve
 */
record ParticleRecording(@NotNull ParticleFacing facing, boolean glowing, @NotNull Vector3f direction, float seconds,
                         @NotNull Map<ParticleChannel, float[]> points) {
    private static final int MAX_TICKS = 600;
    private static final int TICKS_PER_SECOND = 20;
    private static final int MAX_LIGHT = 15;
    private static final float PRECISION = 1000;
    private static final float TOLERANCE = 1 / PRECISION;

    /**
     * Lets a particle live its whole life, and records it.
     *
     * @param particle the particle
     * @param position where it starts
     * @return the recording, or null if the particle is never visible
     */
    @Nullable
    static ParticleRecording of(@NotNull ClientParticle particle, @NotNull Vec3 position) {
        ParticleCamera camera = new ParticleCamera(position);
        ParticleQuads quads = new ParticleQuads();
        List<Quad> ticks = new ArrayList<>();
        Quad first = null;
        while (particle.isAlive() && ticks.size() < MAX_TICKS) {
            particle.extract(quads, camera, 1);
            Quad quad = quads.take();
            if (first == null) {
                first = quad;
            }
            ticks.add(quad);
            particle.tick();
        }

        if (first == null) {
            return null;
        }

        Quaternionf cameraRotation = camera.rotation();
        ParticleFacing facing = facing(first.rotation(), cameraRotation);
        Quaternionf unturned = unturned(facing, first.rotation(), cameraRotation).conjugate();
        Vector3f direction = first.rotation().transform(new Vector3f(0, 0, 1));

        Map<ParticleChannel, float[]> channels = new EnumMap<>(ParticleChannel.class);
        for (ParticleChannel channel : ParticleChannel.values()) {
            channels.put(channel, new float[ticks.size()]);
        }

        Quad shown = first;
        for (int tick = 0; tick < ticks.size(); tick++) {
            Quad quad = ticks.get(tick);
            shown = quad == null ? shown : quad;
            channels.get(ParticleChannel.X)[tick] = shown.position().x;
            channels.get(ParticleChannel.Y)[tick] = shown.position().y;
            channels.get(ParticleChannel.Z)[tick] = shown.position().z;
            channels.get(ParticleChannel.SIZE)[tick] = quad == null ? 0 : shown.size();
            channels.get(ParticleChannel.TEXTURE)[tick] = Mth.floor(shown.u());
            channels.get(ParticleChannel.RED)[tick] = ARGB.redFloat(shown.color());
            channels.get(ParticleChannel.GREEN)[tick] = ARGB.greenFloat(shown.color());
            channels.get(ParticleChannel.BLUE)[tick] = ARGB.blueFloat(shown.color());
            channels.get(ParticleChannel.ALPHA)[tick] = ARGB.alphaFloat(shown.color());

            float rotation = roll(unturned.mul(shown.rotation(), new Quaternionf()));
            float previous = tick == 0 ? 0 : channels.get(ParticleChannel.ROTATION)[tick - 1];
            // Keeps turning the same way after a full turn
            channels.get(ParticleChannel.ROTATION)[tick] = previous + Mth.wrapDegrees(rotation - previous);
        }

        channels.replaceAll((_, values) -> points(values));
        return new ParticleRecording(facing, LightCoordsUtil.block(first.light()) == MAX_LIGHT,
                direction, (float) ticks.size() / TICKS_PER_SECOND, channels);
    }

    /**
     * Gets the variables to send the effect with.
     *
     * @return the variables, in the format of Bedrock
     */
    @NotNull
    JsonArray variables() {
        JsonArray variables = new JsonArray();
        variables.add(variable(ParticleEffect.LIFETIME, this.seconds));
        if (this.facing == ParticleFacing.FIXED) {
            variables.add(variable(ParticleEffect.DIRECTION_X, this.direction.x));
            variables.add(variable(ParticleEffect.DIRECTION_Y, this.direction.y));
            variables.add(variable(ParticleEffect.DIRECTION_Z, this.direction.z));
        }

        this.points.forEach((channel, values) -> {
            if (Math.abs(values[0] - channel.defaultValue()) > TOLERANCE) {
                variables.add(variable(channel.variable(0), values[0]));
            }
            for (int point = 1; point < values.length; point++) {
                if (Math.abs(values[point] - values[0]) > TOLERANCE) {
                    variables.add(variable(channel.variable(point), values[point]));
                }
            }
        });
        return variables;
    }

    private static JsonObject variable(@NotNull String name, float number) {
        JsonObject value = new JsonObject();
        value.addProperty("type", "float");
        value.addProperty("value", Math.round(number * PRECISION) / PRECISION);

        JsonObject variable = new JsonObject();
        variable.addProperty("name", name);
        variable.add("value", value);
        return variable;
    }

    private static float[] points(float @NotNull [] ticks) {
        float[] points = new float[ParticleChannel.POINTS];
        for (int point = 0; point < points.length; point++) {
            float tick = (float) point * (ticks.length - 1) / (points.length - 1);
            int before = Mth.floor(tick);
            points[point] = Mth.lerp(tick - before, ticks[before], ticks[Math.min(before + 1, ticks.length - 1)]);
        }
        return points;
    }

    private static ParticleFacing facing(@NotNull Quaternionf rotation, @NotNull Quaternionf camera) {
        for (ParticleFacing facing : List.of(ParticleFacing.CAMERA, ParticleFacing.UPRIGHT)) {
            Quaternionf turned = unturned(facing, rotation, camera).conjugate().mul(rotation);
            if (Math.abs(turned.x) < TOLERANCE && Math.abs(turned.y) < TOLERANCE) {
                return facing;
            }
        }
        return ParticleFacing.FIXED;
    }

    // Gets how a particle is turned before it is rolled
    private static Quaternionf unturned(@NotNull ParticleFacing facing, @NotNull Quaternionf rotation, @NotNull Quaternionf camera) {
        return switch (facing) {
            case CAMERA -> new Quaternionf(camera);
            case UPRIGHT -> new Quaternionf(0, camera.y, 0, camera.w).normalize();
            case FIXED -> {
                Vector3f direction = rotation.transform(new Vector3f(0, 0, 1));
                yield new Quaternionf().rotationTo(new Vector3f(0, 0, 1), direction);
            }
        };
    }

    private static float roll(@NotNull Quaternionf rotation) {
        return (float) Math.toDegrees(2 * Math.atan2(rotation.z, rotation.w));
    }
}
