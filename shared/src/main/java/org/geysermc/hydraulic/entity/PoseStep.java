package org.geysermc.hydraulic.entity;

import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * A transform a renderer applies before it draws its model.
 *
 * @param kind what it does
 * @param x how much it does so along or around the x axis, in blocks or degrees
 * @param y how much it does so along or around the y axis
 * @param z how much it does so along or around the z axis
 */
record PoseStep(@NotNull Kind kind, @NotNull Value x, @NotNull Value y, @NotNull Value z) {
    private static final String POSE_STACK = "com/mojang/blaze3d/vertex/PoseStack";
    private static final String AXIS = "com/mojang/math/Axis";
    private static final Value ZERO = Value.literal(0);

    static PoseStep translate(double x, double y, double z) {
        return new PoseStep(Kind.TRANSLATE, Value.literal(x), Value.literal(y), Value.literal(z));
    }

    static PoseStep rotate(@NotNull Value x, @NotNull Value y, @NotNull Value z) {
        return new PoseStep(Kind.ROTATE, x, y, z);
    }

    static PoseStep scale(double x, double y, double z) {
        return new PoseStep(Kind.SCALE, Value.literal(x), Value.literal(y), Value.literal(z));
    }

    /**
     * Reads the transforms a method applies.
     *
     * @param invocations what the method calls
     * @param other gets what a call to anything else does to the pose, or null if it does nothing
     * @return the transforms, in the order they are applied
     */
    @NotNull
    static List<PoseStep> read(@NotNull List<Summary.Invocation> invocations, @NotNull Function<Value, PoseStep> other) {
        List<PoseStep> steps = new ArrayList<>();
        Deque<Integer> pushed = new ArrayDeque<>();
        for (Summary.Invocation invocation : invocations) {
            PoseStep step;
            if (!(invocation.call() instanceof Value.InstanceCall(String owner, String name, Value _, List<Value> args)) || !owner.equals(POSE_STACK)) {
                step = other.apply(invocation.call());
            } else if (name.equals("pushPose")) {
                pushed.push(steps.size());
                continue;
            } else if (name.equals("popPose")) {
                steps.subList(pushed.isEmpty() ? steps.size() : pushed.pop(), steps.size()).clear();
                continue;
            } else {
                step = of(name, args);
            }

            if (step != null) {
                steps.add(invocation.condition() == null ? step : step.when(invocation.condition()));
            }
        }

        return steps;
    }

    // Only the overloads that take numbers can be followed
    @Nullable
    private static PoseStep of(@NotNull String name, @NotNull List<Value> args) {
        if (args.size() == 3 && name.equals("translate")) {
            return new PoseStep(Kind.TRANSLATE, args.get(0), args.get(1), args.get(2));
        } else if (args.size() == 3 && name.equals("scale")) {
            return new PoseStep(Kind.SCALE, args.get(0), args.get(1), args.get(2));
        } else if (args.size() == 2 && name.equals("rotateDegrees")) {
            return around(args.get(0), args.get(1));
        } else if (args.size() == 1 && args.getFirst() instanceof Value.InstanceCall(String owner, String unit, Value axis, List<Value> angle) && owner.equals(AXIS)) {
            return around(axis, unit.equals("rotationDegrees") ? angle.getFirst() : new Value.StaticCall("java/lang/Math", "toDegrees", angle));
        }

        return null;
    }

    @Nullable
    private static PoseStep around(@NotNull Value axis, @NotNull Value degrees) {
        // Axis has a constant for turning either way around each axis, such as XP and XN
        if (!(axis instanceof Value.Field(String _, String name)) || name.length() != 2) {
            return null;
        }

        Value angle = name.charAt(1) == 'P' ? degrees : new Value.Operation(Value.Operator.NEGATE, List.of(degrees));
        return switch (name.charAt(0)) {
            case 'X' -> rotate(angle, ZERO, ZERO);
            case 'Y' -> rotate(ZERO, angle, ZERO);
            case 'Z' -> rotate(ZERO, ZERO, angle);
            default -> null;
        };
    }

    @NotNull
    private PoseStep when(@NotNull Value condition) {
        Value otherwise = Value.literal(this.kind == Kind.SCALE ? 1 : 0);
        return this.map(value -> value.equals(otherwise) ? value : new Value.Conditional(condition, value, otherwise));
    }

    /**
     * Rewrites how much of the transform is applied.
     *
     * @param mapper applied to the amount of each axis
     * @return the rewritten transform
     */
    @NotNull
    PoseStep map(@NotNull UnaryOperator<Value> mapper) {
        return new PoseStep(this.kind, mapper.apply(this.x), mapper.apply(this.y), mapper.apply(this.z));
    }

    enum Kind {
        TRANSLATE,
        ROTATE,
        SCALE
    }
}
