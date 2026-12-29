package org.geysermc.hydraulic.entity.animation;

import org.geysermc.conduit.Value;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MolangCompilerTest {
    private static final Value STATE = new Value.Parameter(0);
    private static final Value SPEED = new Value.InstanceField(STATE, "example/State", "speed");
    private static final Value LOW = Value.literal(1);
    private static final Value HIGH = Value.literal(3);

    @Test
    void jomlTakesItsArgumentsInAnotherOrder() {
        assertEquals("math.clamp(query.speed, 1, 3)", compile(new Value.StaticCall("net/minecraft/util/Mth", "clamp", List.of(SPEED, LOW, HIGH))));
        assertEquals("math.clamp(query.speed, 1, 3)", compile(new Value.StaticCall("org/joml/Math", "clamp", List.of(LOW, HIGH, SPEED))));
        assertEquals("math.lerp(1, 3, query.speed)", compile(new Value.StaticCall("net/minecraft/util/Mth", "lerp", List.of(SPEED, LOW, HIGH))));
        assertEquals("math.lerp(1, 3, query.speed)", compile(new Value.StaticCall("org/joml/Math", "lerp", List.of(LOW, HIGH, SPEED))));
    }

    @Test
    void readsTheInitialPoseOfParts() {
        Value head = new Value.InstanceField(new Value.This(), "example/Model", "head");
        Value pose = new Value.InstanceCall("net/minecraft/client/model/geom/ModelPart", "getInitialPose", head, List.of());
        assertEquals("5", compile(new Value.InstanceCall("net/minecraft/client/model/geom/PartPose", "y", pose, List.of())));
    }

    @Test
    void partsOfTheModelExist() {
        Value head = new Value.InstanceField(new Value.This(), "example/Model", "head");
        assertEquals("1", compile(new Value.Operation(Value.Operator.NOT_EQUAL, List.of(head, Value.literal(null)))));
        assertNull(compile(new Value.Operation(Value.Operator.NOT_EQUAL, List.of(new Value.InstanceField(STATE, "example/State", "held"), Value.literal(null)))));
    }

    @Test
    void entitiesAreIdleUnlessTheClientKnowsOtherwise() {
        Value attack = new Value.InstanceField(STATE, "example/State", "attack");
        assertEquals("0", compile(new Value.InstanceCall("net/minecraft/world/entity/AnimationState", "isStarted", attack, List.of())));
        assertEquals("1", compile(new Value.InstanceCall("net/minecraft/client/renderer/block/BlockModelRenderState", "isEmpty", attack, List.of())));
        assertNull(compile(new Value.InstanceCall("example/Attack", "isEmpty", attack, List.of())));
    }

    @Nullable
    private static String compile(@NotNull Value value) {
        MolangCompiler compiler = new MolangCompiler(new MolangCompiler.Inputs() {
            @Override
            public String state(@NotNull String field) {
                return field.equals("speed") ? "query.speed" : null;
            }

            @Override
            public Double rest(@NotNull Value receiver, @NotNull String field) {
                return !(receiver instanceof Value.InstanceField(Value.This _, String _, String _)) ? null : field.equals("y") ? 5d : 1d;
            }

            @Override
            public String property(@NotNull Value value) {
                return null;
            }
        }, "test");
        compiler.add(value);
        return compiler.compile(value);
    }
}
