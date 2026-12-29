package org.geysermc.hydraulic.entity;

import net.minecraft.resources.Identifier;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.entity.animation.AnimationCompiler.Channel;
import org.geysermc.hydraulic.entity.runtime.ValueEvaluator;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RendererPoseTest {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("test", "thing");
    private static final Value ZERO = Value.literal(0);
    private static final PoseStep FACING = PoseStep.rotate(ZERO, minus(Value.literal(180), state("bodyRot")), ZERO);
    private static final PoseStep FLIPPED = PoseStep.scale(-1, -1, 1);
    private static final PoseStep ON_THE_GROUND = PoseStep.translate(0, -1.5, 0);

    @Test
    void livingEntitiesAreAlreadyInPlace() {
        JavaEntityModel model = model(1);
        RendererPose pose = RendererPose.of(ID, model, List.of(FACING, FLIPPED, ON_THE_GROUND), true, 0);
        assertSame(model, pose.model());
        assertTrue(pose.channels().isEmpty());
    }

    @Test
    void scaledLivingEntity() {
        List<PoseStep> steps = List.of(FACING, FLIPPED, PoseStep.scale(3, 3, 3), ON_THE_GROUND);
        assertTrue(RendererPose.of(ID, model(1), steps, true, 0).channels().isEmpty());
        assertPlacedLikeJava(steps, true, 0, 1);
    }

    @Test
    void unevenlyScaledLivingEntity() {
        assertPlacedLikeJava(List.of(FACING, FLIPPED, PoseStep.scale(1, 2, 1.5), ON_THE_GROUND), true, 0, 1);
    }

    @Test
    void boatNeedsNoAnimation() {
        List<PoseStep> steps = List.of(PoseStep.translate(0, 0.375, 0), PoseStep.rotate(ZERO, minus(Value.literal(180), state("yRot")), ZERO),
                FLIPPED, PoseStep.rotate(ZERO, Value.literal(90), ZERO));
        RendererPose pose = RendererPose.of(ID, model(1), steps, false, 0);
        assertTrue(pose.channels().isEmpty());
        assertEquals(new Vector3f(0, (float) Math.PI / 2, 0), rotation(pose.model().parts().getFirst().pose()));
        assertPlacedLikeJava(steps, false, 0, 1);
        assertPlacedLikeJava(steps, false, 90, 1);
    }

    @Test
    void arrowPointsWhereItFlies() {
        assertPlacedLikeJava(List.of(PoseStep.rotate(ZERO, minus(state("yRot"), Value.literal(90)), ZERO), PoseStep.rotate(ZERO, ZERO, state("xRot"))), false, 0, 1);
    }

    @Test
    void transformsAreAppliedInOrder() {
        assertPlacedLikeJava(List.of(PoseStep.translate(0.25, 0.5, -1), PoseStep.rotate(state("xRot"), ZERO, ZERO), PoseStep.rotate(ZERO, state("yRot"), ZERO),
                PoseStep.translate(1, 0, 0.5), PoseStep.scale(2, 2, 2)), false, 0, 1);
    }

    @Test
    void scaledMesh() {
        assertPlacedLikeJava(List.of(FACING, FLIPPED, PoseStep.scale(2, 2, 2), ON_THE_GROUND), true, 0, 0.5f);
    }

    // Compares where a point of the model ends up on Java with where Bedrock draws it
    private static void assertPlacedLikeJava(List<PoseStep> steps, boolean living, float turn, float scale) {
        State state = new State();
        Vector3f point = new Vector3f(3, -7, 11);

        Matrix4f java = new Matrix4f();
        for (PoseStep step : steps) {
            apply(java, step.kind(), number(step.x(), state), number(step.y(), state), number(step.z(), state));
        }
        java.translate(0, 1.5f * (1 - scale), 0).scale(scale);
        Vector3f expected = java.transformPosition(new Vector3f(point).div(16));

        RendererPose pose = RendererPose.of(ID, model(scale), steps, living, turn);
        Matrix4f bones = new Matrix4f();
        List<JavaEntityModel.Part> parts = pose.model().parts();
        while (!parts.getFirst().name().equals("body")) {
            JavaEntityModel.Part bone = parts.getFirst();
            JavaEntityModel.Pose rest = bone.pose();
            float[] position = channel(pose, bone, Channel.Kind.POSITION, 0, state);
            float[] rotation = channel(pose, bone, Channel.Kind.ROTATION, 0, state);
            float[] size = channel(pose, bone, Channel.Kind.SCALE, 1, state);
            bones.translate(rest.x() + position[0], rest.y() - position[1], rest.z() + position[2])
                    .rotateZYX(rest.zRot() + radians(rotation[2]), rest.yRot() + radians(rotation[1]), rest.xRot() + radians(rotation[0]))
                    .scale(size[0] * rest.scale(), size[1] * rest.scale(), size[2] * rest.scale());
            parts = bone.children();
        }

        // Bedrock's entities face the other way and are mirrored
        Vector3f placed = bones.transformPosition(new Vector3f(point));
        Vector3f actual = new Matrix4f().rotateY(radians(180 - (living ? state.bodyRot : state.yRot) - turn))
                .transformPosition(new Vector3f(-placed.x, 24 - placed.y, placed.z).div(16));
        assertEquals(0, expected.distance(actual), 1e-3f, () -> expected + " but was " + actual);
    }

    private static float[] channel(RendererPose pose, JavaEntityModel.Part bone, Channel.Kind kind, float otherwise, State state) {
        Value[] values = pose.channels().getOrDefault(bone.name(), Map.of()).get(kind);
        float[] numbers = new float[3];
        for (int axis = 0; axis < 3; axis++) {
            numbers[axis] = values == null ? otherwise : number(values[axis], state);
        }
        return numbers;
    }

    private static void apply(Matrix4f pose, PoseStep.Kind kind, float x, float y, float z) {
        switch (kind) {
            case TRANSLATE -> pose.translate(x, y, z);
            case ROTATE -> pose.rotateZYX(radians(z), radians(y), radians(x));
            case SCALE -> pose.scale(x, y, z);
        }
    }

    private static JavaEntityModel model(float scale) {
        JavaEntityModel.Part body = new JavaEntityModel.Part("body", JavaEntityModel.Pose.ZERO, List.of(), List.of());
        return new JavaEntityModel("test", "thing", "main", 64, 64, List.of(body), scale);
    }

    private static Value state(String field) {
        return new Value.InstanceField(new Value.Parameter(0), "", field);
    }

    private static Value minus(Value a, Value b) {
        return new Value.Operation(Value.Operator.SUBTRACT, List.of(a, b));
    }

    private static float number(Value value, State state) {
        return (float) ValueEvaluator.number(new ValueEvaluator().evaluate(value, state));
    }

    private static Vector3f rotation(JavaEntityModel.Pose pose) {
        Vector3f rotation = new Vector3f(pose.xRot(), pose.yRot(), pose.zRot());
        return rotation.equals(new Vector3f(0, rotation.y, 0), 1e-3f) ? new Vector3f(0, rotation.y, 0) : rotation;
    }

    private static float radians(float degrees) {
        return (float) Math.toRadians(degrees);
    }

    private static final class State {
        private final float bodyRot = 37;
        private final float yRot = 73;
        private final float xRot = 21;
    }
}
