package org.geysermc.hydraulic.entity.animation;

import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Type;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Searches and rewrites summarized values.
 */
public final class Values {
    private static final String CONSTRUCTOR = "<init>";

    /**
     * Checks whether a value or anything it is built from matches.
     *
     * @param value the value
     * @param test the test
     * @return whether anything matches
     */
    public static boolean contains(@Nullable Value value, @NotNull Predicate<Value> test) {
        return find(value, test) != null;
    }

    /**
     * Finds the first value that matches, out of a value and everything it is built from.
     *
     * @param value the value
     * @param test the test
     * @return the value that matches, or null if there is none
     */
    @Nullable
    public static Value find(@Nullable Value value, @NotNull Predicate<Value> test) {
        return find(value, test, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    @Nullable
    private static Value find(@Nullable Value value, @NotNull Predicate<Value> test, @NotNull Set<Value> seen) {
        if (value == null || !seen.add(value)) {
            return null;
        }

        if (test.test(value)) {
            return value;
        }

        for (Value child : children(value)) {
            Value found = find(child, test, seen);
            if (found != null) {
                return found;
            }
        }

        return null;
    }

    /**
     * Gets the class of what a lambda creates.
     *
     * @param factory the lambda
     * @return the name of the class, or null if it isn't known
     */
    @Nullable
    public static String created(@NotNull Value.Lambda factory) {
        if (factory.implMethod() == null) {
            return null;
        }

        String created = factory.implMethod().equals(CONSTRUCTOR)
                ? factory.implOwner().replace('/', '.')
                : Type.getReturnType(factory.implDescriptor()).getClassName();
        return created.equals(Object.class.getName()) ? null : created;
    }

    /**
     * Rewrites a value from the leaves up, rewriting a value shared by several parents only once.
     *
     * @param value the value
     * @param mapper applied to every value, after what it is built from has been rewritten
     * @return the rewritten value
     */
    @NotNull
    public static Value map(@NotNull Value value, @NotNull Function<Value, Value> mapper) {
        return map(value, mapper, new IdentityHashMap<>());
    }

    /**
     * Rewrites every value in a summary.
     *
     * @param summary the summary
     * @param mapper applied to every value, after what it is built from has been rewritten
     * @return the rewritten summary
     */
    @NotNull
    public static Summary map(@NotNull Summary summary, @NotNull Function<Value, Value> mapper) {
        UnaryOperator<Value> map = value -> value == null ? null : map(value, mapper);
        return new Summary(map.apply(summary.returned()),
                summary.assignments().stream()
                        .map(assignment -> new Summary.Assignment(map.apply(assignment.target()), assignment.className(), assignment.field(), map.apply(assignment.value())))
                        .toList(),
                summary.invocations().stream()
                        .map(invocation -> new Summary.Invocation(map.apply(invocation.condition()), map.apply(invocation.call())))
                        .toList());
    }

    /**
     * Fills in the parameters a summary reads.
     *
     * @param summary the summary of a method
     * @param args the arguments the method is called with
     * @return the summary for those arguments
     */
    @NotNull
    public static Summary withArguments(@NotNull Summary summary, @NotNull List<Value> args) {
        return map(summary, value -> value instanceof Value.Parameter(int index) && index < args.size() ? args.get(index) : value);
    }

    @NotNull
    private static Value map(@NotNull Value value, @NotNull Function<Value, Value> mapper, @NotNull Map<Value, Value> done) {
        Value existing = done.get(value);
        if (existing != null) {
            return existing;
        }

        Value mapped = switch (value) {
            case Value.Operation(Value.Operator operator, List<Value> operands) -> new Value.Operation(operator, mapAll(operands, mapper, done));
            case Value.Conditional(Value condition, Value then, Value otherwise) ->
                    new Value.Conditional(map(condition, mapper, done), map(then, mapper, done), map(otherwise, mapper, done));
            case Value.InstanceCall(String owner, String name, Value receiver, List<Value> args) ->
                    new Value.InstanceCall(owner, name, map(receiver, mapper, done), mapAll(args, mapper, done));
            case Value.StaticCall(String owner, String name, List<Value> args) -> new Value.StaticCall(owner, name, mapAll(args, mapper, done));
            case Value.InstanceField(Value receiver, String owner, String field) -> new Value.InstanceField(map(receiver, mapper, done), owner, field);
            case Value.InstanceOf(Value inner, String type) -> new Value.InstanceOf(map(inner, mapper, done), type);
            case Value.Constructed(String type, List<Value> args) -> new Value.Constructed(type, mapAll(args, mapper, done));
            default -> value;
        };

        Value result = mapper.apply(mapped);
        done.put(value, result);
        return result;
    }

    @NotNull
    private static List<Value> mapAll(@NotNull List<Value> values, @NotNull Function<Value, Value> mapper, @NotNull Map<Value, Value> done) {
        List<Value> out = new ArrayList<>(values.size());
        for (Value value : values) {
            out.add(map(value, mapper, done));
        }

        return out;
    }

    @NotNull
    private static List<Value> children(@NotNull Value value) {
        return switch (value) {
            case Value.Operation(Value.Operator _, List<Value> operands) -> operands;
            case Value.Conditional(Value condition, Value then, Value otherwise) -> List.of(condition, then, otherwise);
            case Value.InstanceCall(String _, String _, Value receiver, List<Value> args) -> {
                List<Value> all = new ArrayList<>(args);
                all.add(receiver);
                yield all;
            }
            case Value.StaticCall(String _, String _, List<Value> args) -> args;
            case Value.InstanceField(Value receiver, String _, String _) -> List.of(receiver);
            case Value.InstanceOf(Value inner, String _) -> List.of(inner);
            case Value.Constructed(String _, List<Value> args) -> args;
            case Value.Lambda lambda -> lambda.captures();
            default -> List.of();
        };
    }
}
