package org.geysermc.hydraulic.entity;

import net.minecraft.resources.Identifier;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.entity.animation.AnimationCompiler.Channel;
import org.geysermc.hydraulic.entity.animation.MolangCompiler;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A model placed in the world like its renderer does. Bedrock always stands an entity's model on the ground, facing where
 * the entity does, so whatever a renderer does differently is applied by bones the model is attached to.
 *
 * @param model the model, attached to those bones
 * @param channels the transforms of those bones that depend on the entity, by the bone's name
 */
public record RendererPose(@NotNull JavaEntityModel model, @NotNull Map<String, Map<Channel.Kind, Value[]>> channels) {
    /**
     * How many degrees further than on Java Geyser turns boats, as Bedrock's own are drawn sideways.
     */
    public static final float BOAT_TURN = 90;

    private static final String BONE = "renderer_pose";
    private static final float PIXELS = 16;
    // Models are upside down, with their origin this many blocks above the ground
    private static final float ORIGIN = 1.5f;
    private static final float TOLERANCE = 1e-3f;
    private static final Value ZERO = Value.literal(0);

    /**
     * Places a model.
     *
     * @param id the identifier of the entity type, which the placed model is named after
     * @param model the model
     * @param steps the transforms its renderer applies before drawing it
     * @param living whether the entity is a living entity, which turn their body on their own
     * @param turn how many degrees further than on Java the entity is turned
     * @return the placed model, which is the model itself if it's already where it should be
     */
    @NotNull
    static RendererPose of(@NotNull Identifier id, @NotNull JavaEntityModel model, @NotNull List<PoseStep> steps, boolean living, float turn) {
        Value yaw = new Value.InstanceField(new Value.Parameter(0), "", living ? "bodyRot" : "yRot");
        // Undoes how Bedrock turns the entity, which most renderers then do themselves
        Value facing = new Value.Operation(Value.Operator.SUBTRACT, List.of(Value.literal(180 - turn), yaw));
        List<PoseStep> chain = bedrockSteps(steps, facing);
        if (new Chain(chain).bones.isEmpty()) {
            return new RendererPose(model, Map.of());
        }

        // The mesh is scaled about the point the model stands on, which is no longer the entity's
        float scale = model.scale();
        List<PoseStep> scaled = new ArrayList<>(steps);
        scaled.add(PoseStep.translate(0, ORIGIN * (1 - scale), 0));
        scaled.add(PoseStep.scale(scale, scale, scale));

        List<JavaEntityModel.Part> parts = model.parts();
        Map<String, Map<Channel.Kind, Value[]>> channels = new HashMap<>();
        List<Bone> bones = new Chain(bedrockSteps(scaled, facing)).bones;
        for (int i = bones.size() - 1; i >= 0; i--) {
            String name = BONE + i;
            parts = List.of(new JavaEntityModel.Part(name, bones.get(i).pose(), List.of(), parts));
            if (!bones.get(i).channels().isEmpty()) {
                channels.put(name, bones.get(i).channels());
            }
        }

        String path = id.getPath() + "." + model.path();
        return new RendererPose(new JavaEntityModel(id.getNamespace(), path, model.layer(), model.textureWidth(), model.textureHeight(), parts, 1), channels);
    }

    /**
     * Rewrites what a renderer does to what is left to do on Bedrock, in the units and directions its bones use.
     */
    @NotNull
    private static List<PoseStep> bedrockSteps(@NotNull List<PoseStep> steps, @NotNull Value facing) {
        List<PoseStep> chain = new ArrayList<>();
        chain.add(PoseStep.translate(0, -ORIGIN * PIXELS, 0));
        chain.add(PoseStep.rotate(ZERO, facing, ZERO));
        for (PoseStep step : steps) {
            chain.add(switch (step.kind()) {
                case TRANSLATE -> new PoseStep(step.kind(), multiply(step.x(), -PIXELS), multiply(step.y(), PIXELS), multiply(step.z(), PIXELS));
                case ROTATE -> new PoseStep(step.kind(), multiply(step.x(), -1), multiply(step.y(), -1), step.z());
                case SCALE -> step;
            });
        }
        chain.add(PoseStep.rotate(ZERO, ZERO, Value.literal(180)));

        // Moving straight up makes no difference to turning around, so both turns can be done as one
        for (int i = 2; i < chain.size() && isVertical(chain.get(i)); i++) {
            if (chain.get(i).kind() == PoseStep.Kind.ROTATE) {
                Value both = new Value.Operation(Value.Operator.ADD, List.of(facing, chain.remove(i).y()));
                chain.set(1, PoseStep.rotate(ZERO, both, ZERO));
                break;
            }
        }

        return chain;
    }

    private static boolean isVertical(@NotNull PoseStep step) {
        return step.kind() != PoseStep.Kind.SCALE && isZero(step.x()) && isZero(step.z());
    }

    private static boolean isZero(@NotNull Value value) {
        Double constant = MolangCompiler.constant(value);
        return constant != null && constant == 0;
    }

    @NotNull
    private static Value multiply(@NotNull Value value, float factor) {
        return new Value.Operation(Value.Operator.MULTIPLY, List.of(value, Value.literal(factor)));
    }

    /**
     * The bones needed to apply a list of transforms, in which consecutive ones that are always the same share a bone.
     */
    private static final class Chain {
        private final List<Bone> bones = new ArrayList<>();
        private Matrix4f constant = new Matrix4f();

        private Chain(@NotNull List<PoseStep> steps) {
            for (PoseStep step : steps) {
                Double x = MolangCompiler.constant(step.x());
                Double y = MolangCompiler.constant(step.y());
                Double z = MolangCompiler.constant(step.z());
                if (x != null && y != null && z != null) {
                    this.apply(step.kind(), x.floatValue(), y.floatValue(), z.floatValue());
                } else {
                    this.addConstant();
                    this.bones.add(new Bone(JavaEntityModel.Pose.ZERO, Map.of(channel(step.kind()), new Value[] { step.x(), step.y(), step.z() })));
                }
            }
            this.addConstant();
        }

        // Bedrock's bones turn the other way around the x and z axes
        private void apply(@NotNull PoseStep.Kind kind, float x, float y, float z) {
            switch (kind) {
                case TRANSLATE -> this.constant.translate(x, y, z);
                case ROTATE -> this.constant.rotateZYX((float) Math.toRadians(-z), (float) Math.toRadians(y), (float) Math.toRadians(-x));
                case SCALE -> this.constant.scale(x, y, z);
            }
        }

        private void addConstant() {
            if (this.constant.equals(new Matrix4f(), TOLERANCE)) {
                return;
            }

            Vector3f position = this.constant.getTranslation(new Vector3f());
            Vector3f rotation = this.constant.getNormalizedRotation(new Quaternionf()).getEulerAnglesZYX(new Vector3f());
            float quarter = Math.copySign((float) Math.PI / 2, rotation.y);
            if (Math.abs(rotation.y - quarter) < TOLERANCE) {
                // The x and z axes line up when turned this far, so everything can be done around one of them
                rotation.set(rotation.x - Math.signum(quarter) * rotation.z, quarter, 0);
            }

            Vector3f scale = this.constant.getScale(new Vector3f());
            boolean uniform = scale.equals(new Vector3f(scale.x), TOLERANCE);

            // Parts are placed in Java's space, where down is up
            JavaEntityModel.Pose pose = new JavaEntityModel.Pose(position.x, -position.y, position.z, -rotation.x, rotation.y, -rotation.z, uniform ? scale.x : 1);
            this.bones.add(new Bone(pose, uniform ? Map.of() : Map.of(Channel.Kind.SCALE,
                    new Value[] { Value.literal(scale.x), Value.literal(scale.y), Value.literal(scale.z) })));
            this.constant = new Matrix4f();
        }

        @NotNull
        private static Channel.Kind channel(@NotNull PoseStep.Kind kind) {
            return switch (kind) {
                case TRANSLATE -> Channel.Kind.POSITION;
                case ROTATE -> Channel.Kind.ROTATION;
                case SCALE -> Channel.Kind.SCALE;
            };
        }
    }

    private record Bone(@NotNull JavaEntityModel.Pose pose, @NotNull Map<Channel.Kind, Value[]> channels) {
    }
}
