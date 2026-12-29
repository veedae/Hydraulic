package org.geysermc.hydraulic.entity.animation;

import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.entity.JavaEntityModel;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Walks like vanilla's animals do, for models with animations that can't be converted. The legs and the head are found
 * by the names of their parts, such as {@code front_left_leg}.
 */
public final class VanillaWalk {
    private static final Value ROOT = new Value.Parameter(0);
    private static final String MODEL_PART = "net/minecraft/client/model/geom/ModelPart";
    // How fast legs move, and how far horses swing them
    private static final float SPEED = 0.6662f;
    private static final float SWING = 0.5f;

    private final List<Summary.Assignment> assignments = new ArrayList<>();
    private boolean hasHead;

    private VanillaWalk() {
    }

    /**
     * Creates the animation.
     *
     * @param model the model to animate
     * @return what the model's {@code setupAnim} would do
     */
    @NotNull
    public static Summary setupAnim(@NotNull JavaEntityModel model) {
        VanillaWalk walk = new VanillaWalk();
        walk.animate(model.parts(), ROOT);
        return new Summary(null, walk.assignments, List.of());
    }

    private void animate(@NotNull List<JavaEntityModel.Part> parts, @NotNull Value parent) {
        for (JavaEntityModel.Part part : parts) {
            Value target = new Value.InstanceCall(MODEL_PART, "getChild", parent, List.of(Value.literal(part.name())));
            // Leaves out the numbers that keep names unique
            Set<String> words = Set.copyOf(List.of(AnimationCompiler.snake(part.name()).replaceAll("[0-9]", "").split("_+")));
            if (words.contains("leg")) {
                // Legs that are diagonal from each other move together. Parts of a leg move along with it
                boolean opposite = words.contains("left") != words.contains("front");
                this.rotate(target, "xRot", part.pose().xRot(), legRotation(opposite));
                continue;
            }

            if (words.contains("head") && !this.hasHead) {
                this.hasHead = true;
                this.rotate(target, "xRot", part.pose().xRot(), radians("xRot"));
                this.rotate(target, "yRot", part.pose().yRot(), radians("yRot"));
            }

            this.animate(part.children(), target);
        }
    }

    private void rotate(@NotNull Value target, @NotNull String field, float rest, @NotNull Value rotation) {
        this.assignments.add(new Summary.Assignment(target, MODEL_PART, field, operation(Value.Operator.ADD, Value.literal(rest), rotation)));
    }

    private static Value legRotation(boolean opposite) {
        Value stride = operation(Value.Operator.MULTIPLY, state("walkAnimationPos"), Value.literal(SPEED));
        Value phase = operation(Value.Operator.ADD, stride, Value.literal(opposite ? (float) Math.PI : 0f));
        Value swing = new Value.StaticCall("java/lang/Math", "cos", List.of(phase));
        return operation(Value.Operator.MULTIPLY, operation(Value.Operator.MULTIPLY, swing, Value.literal(SWING)), state("walkAnimationSpeed"));
    }

    private static Value radians(String field) {
        return operation(Value.Operator.MULTIPLY, state(field), Value.literal((float) Math.toRadians(1)));
    }

    // The render state is the first parameter of setupAnim
    private static Value state(String field) {
        return new Value.InstanceField(new Value.Parameter(0), "", field);
    }

    private static Value operation(Value.Operator operator, Value left, Value right) {
        return new Value.Operation(operator, List.of(left, right));
    }
}
