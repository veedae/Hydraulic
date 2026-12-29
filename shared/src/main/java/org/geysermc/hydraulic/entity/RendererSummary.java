package org.geysermc.hydraulic.entity;

import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.entity.animation.Values;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * What a renderer does, including what it inherits from vanilla's renderers.
 *
 * @param rendererClass the internal name of the renderer's class
 * @param constructor the constructor it is created with, or null if it can't be read
 * @param extract its {@code extractRenderState}, or null if it can't be read
 * @param submit its {@code submit}, or null if it draws its entity the way all living entities are
 * @param model the model it draws its entity with, or null if it isn't known
 * @param texture the location of the texture it draws its entity with, or null if it isn't known
 * @param itemScale how large it draws an item, where one is the size of a snowball, or null if it doesn't draw one
 * @param living whether it draws a living entity
 * @param pose the transforms it applies before drawing the model, or null if they aren't known
 */
record RendererSummary(@NotNull String rendererClass, @Nullable Summary constructor, @Nullable Summary extract, @Nullable Summary submit,
                       @Nullable Value model, @Nullable Value texture, @Nullable Float itemScale,
                       boolean living, @Nullable List<PoseStep> pose) {
    // What every renderer draws, whatever the entity looks like
    private static final Set<String> SHARED = Set.of("submitLeash", "submitNameTag");
    private static final Value COLLECTOR = new Value.Parameter(2);
    private static final String IS_BABY = "isBaby";
    // What renderers give the items and blocks to show to, along with where to put their model
    private static final Set<String> RESOLVERS = Set.of("net/minecraft/client/renderer/item/ItemModelResolver", "net/minecraft/client/renderer/block/BlockModelResolver");

    /**
     * Gets everything the renderer's model may be created in, most likely first.
     *
     * @param baby whether to get the model of babies rather than of adults
     * @return the values
     */
    @NotNull
    List<Value> modelSources(boolean baby) {
        List<Value> sources = new ArrayList<>();
        if (this.model != null) {
            sources.add(this.model);
        }

        if (this.constructor != null) {
            this.constructor.invocations().forEach(invocation -> sources.add(invocation.call()));
            this.constructor.assignments().forEach(assignment -> sources.add(assignment.value()));
        }

        sources.replaceAll(source -> Values.map(source, value -> chooseByAge(value, baby)));
        return sources;
    }

    @NotNull
    private static Value chooseByAge(@NotNull Value value, boolean baby) {
        Boolean choice = value instanceof Value.Conditional conditional ? answer(conditional.condition(), baby) : null;
        return choice == null ? value : choice ? ((Value.Conditional) value).then() : ((Value.Conditional) value).otherwise();
    }

    // Answers a condition that depends on the entity's age, or gives null if it takes more to know
    @Nullable
    private static Boolean answer(@NotNull Value condition, boolean baby) {
        return switch (condition) {
            case Value.InstanceField(Value _, String _, String field) when field.equals(IS_BABY) -> baby;
            case Value.Operation(Value.Operator operator, List<Value> operands) when operator == Value.Operator.LOGICAL_NOT -> {
                Boolean negated = answer(operands.getFirst(), baby);
                yield negated == null ? null : !negated;
            }

            // Java compares what it reads from a field with zero
            case Value.Operation(Value.Operator operator, List<Value> operands)
                    when (operator == Value.Operator.EQUAL || operator == Value.Operator.NOT_EQUAL) && operands.getLast().equals(Value.literal(0)) -> {
                Boolean compared = answer(operands.getFirst(), baby);
                yield compared == null ? null : compared == (operator == Value.Operator.NOT_EQUAL);
            }

            // Such as renderers that check whether they have a model for babies at all
            case Value.Operation(Value.Operator operator, List<Value> operands) when operator == Value.Operator.LOGICAL_AND ->
                    operands.stream().map(operand -> answer(operand, baby)).anyMatch(Boolean.FALSE::equals) ? false : null;
            default -> null;
        };
    }

    /**
     * Gets the item or block that the renderer asks the entity for to draw it.
     *
     * @return the stack or the state, reading the entity as {@link Value.Parameter} zero, or null if it doesn't draw any
     */
    @Nullable
    Value shownItem() {
        for (Summary.Invocation invocation : this.extract == null ? List.<Summary.Invocation>of() : this.extract.invocations()) {
            if (invocation.call() instanceof Value.InstanceCall(String owner, String _, Value _, List<Value> args) && RESOLVERS.contains(owner) && args.size() > 1) {
                return args.get(1);
            }
        }
        return null;
    }

    /**
     * Checks whether the renderer leaves its entity invisible.
     *
     * @return whether it does, which is false if it isn't known
     */
    boolean drawsNothing() {
        return this.submit != null && this.submit.invocations().stream()
                .map(Summary.Invocation::call)
                .filter(call -> !(call instanceof Value.InstanceCall instance && SHARED.contains(instance.methodName())))
                .noneMatch(call -> Values.contains(call, COLLECTOR::equals));
    }
}
