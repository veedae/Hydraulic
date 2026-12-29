package org.geysermc.hydraulic.particle;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * The Bedrock effect that shows a type of particle. It doesn't have any behaviour of its own, but follows the curves
 * it is sent with.
 *
 * @param type the type of particle
 * @param facing which way it is turned
 * @param glowing whether it is as bright as possible, instead of being lit by the world
 */
record ParticleEffect(@NotNull Identifier type, @NotNull ParticleFacing facing, boolean glowing) {
    static final String LIFETIME = "variable.lifetime";
    static final String DIRECTION_X = "variable.direction_x";
    static final String DIRECTION_Y = "variable.direction_y";
    static final String DIRECTION_Z = "variable.direction_z";

    private static final String FORMAT_VERSION = "1.10.0";

    /**
     * Gets every effect a type of particle can use, as which one it needs is only known once there is a particle.
     *
     * @param type the type
     * @return the effects
     */
    @NotNull
    static List<ParticleEffect> all(@NotNull Identifier type) {
        List<ParticleEffect> effects = new ArrayList<>();
        for (ParticleFacing facing : ParticleFacing.values()) {
            effects.add(new ParticleEffect(type, facing, false));
            effects.add(new ParticleEffect(type, facing, true));
        }
        return effects;
    }

    /**
     * Gets the name of the effect.
     *
     * @return the identifier used on Bedrock
     */
    @NotNull
    String identifier() {
        return this.type + this.facing.suffix() + (this.glowing ? "_glowing" : "");
    }

    /**
     * Creates the file of the effect.
     *
     * @param texture the path of the image with every texture of the particle, next to each other
     * @param textures how many textures there are
     * @return the file
     */
    @NotNull
    JsonObject toJson(@NotNull String texture, int textures) {
        JsonObject parameters = new JsonObject();
        parameters.addProperty("material", "particles_blend");
        parameters.addProperty("texture", texture);

        JsonObject description = new JsonObject();
        description.addProperty("identifier", this.identifier());
        description.add("basic_render_parameters", parameters);

        JsonObject curves = new JsonObject();
        for (ParticleChannel channel : ParticleChannel.values()) {
            curves.add(channel.variable(), curve(channel));
        }

        JsonObject effect = new JsonObject();
        effect.add("description", description);
        effect.add("curves", curves);
        effect.add("components", this.components(textures));

        JsonObject file = new JsonObject();
        file.addProperty("format_version", FORMAT_VERSION);
        file.add("particle_effect", effect);
        return file;
    }

    private static JsonObject curve(@NotNull ParticleChannel channel) {
        // Points that are the same as the first one aren't sent
        String first = channel.variable(0) + " ?? " + channel.defaultValue();
        JsonArray points = new JsonArray();
        points.add(first);
        for (int point = 1; point < ParticleChannel.POINTS; point++) {
            points.add(channel.variable(point) + " ?? " + first);
        }

        JsonObject curve = new JsonObject();
        curve.addProperty("type", "linear");
        curve.addProperty("input", "variable.particle_age");
        curve.addProperty("horizontal_range", "variable.particle_lifetime");
        curve.add("nodes", points);
        return curve;
    }

    private JsonObject components(int textures) {
        JsonObject rate = new JsonObject();
        rate.addProperty("num_particles", 1);

        JsonObject emitter = new JsonObject();
        emitter.addProperty("active_time", LIFETIME);

        JsonObject lifetime = new JsonObject();
        lifetime.addProperty("max_lifetime", LIFETIME);

        JsonObject motion = new JsonObject();
        motion.add("relative_position", array(ParticleChannel.X.variable(), ParticleChannel.Y.variable(), ParticleChannel.Z.variable()));
        motion.addProperty("rotation", ParticleChannel.ROTATION.variable());
        if (this.facing == ParticleFacing.FIXED) {
            motion.add("direction", array(DIRECTION_X, DIRECTION_Y, DIRECTION_Z));
        }

        JsonObject uv = new JsonObject();
        uv.addProperty("texture_width", textures);
        uv.addProperty("texture_height", 1);
        uv.add("uv", array("math.round(" + ParticleChannel.TEXTURE.variable() + ")", "0"));
        uv.add("uv_size", array("1", "1"));

        JsonObject billboard = new JsonObject();
        billboard.add("size", array(ParticleChannel.SIZE.variable(), ParticleChannel.SIZE.variable()));
        billboard.addProperty("facing_camera_mode", this.facing.cameraMode());
        billboard.add("uv", uv);

        JsonObject tint = new JsonObject();
        tint.add("color", array(ParticleChannel.RED.variable(), ParticleChannel.GREEN.variable(),
                ParticleChannel.BLUE.variable(), ParticleChannel.ALPHA.variable()));

        JsonObject components = new JsonObject();
        components.add("minecraft:emitter_rate_instant", rate);
        components.add("minecraft:emitter_lifetime_once", emitter);
        components.add("minecraft:emitter_shape_point", new JsonObject());
        components.add("minecraft:particle_lifetime_expression", lifetime);
        components.add("minecraft:particle_motion_parametric", motion);
        components.add("minecraft:particle_appearance_billboard", billboard);
        components.add("minecraft:particle_appearance_tinting", tint);
        if (!this.glowing) {
            components.add("minecraft:particle_appearance_lighting", new JsonObject());
        }
        return components;
    }

    private static JsonArray array(@NotNull String... expressions) {
        JsonArray array = new JsonArray();
        for (String expression : expressions) {
            array.add(expression);
        }
        return array;
    }
}
