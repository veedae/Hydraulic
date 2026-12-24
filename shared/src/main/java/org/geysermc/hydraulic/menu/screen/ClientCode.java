package org.geysermc.hydraulic.menu.screen;

import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.geysermc.conduit.VirtualMachine;
import org.geysermc.conduit.VirtualMachineFactory;
import org.geysermc.hydraulic.entity.runtime.ValueEvaluator;
import org.geysermc.hydraulic.util.ModClasses;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.classfile.ClassModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.reflect.AccessFlag;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Evaluates what the client code of a mod does. A server can't run it, so what its objects do is read from their code.
 */
final class ClientCode extends ValueEvaluator {
    private static final String MINECRAFT = "net/minecraft/";

    private final ConduitContext context;
    private final VirtualMachine vm;

    ClientCode(@NotNull ConduitContext context) {
        this.context = context;
        this.vm = VirtualMachineFactory.create(context).await();
    }

    /**
     * A call of a method, which the values in the method's summary are evaluated in.
     *
     * @param call the call
     * @param caller what the call itself is evaluated in
     */
    record Call(@NotNull Value.InstanceCall call, @NotNull Object caller) {
    }

    @Override
    @Nullable
    public Object evaluate(@NotNull Value value, @NotNull Object subject) {
        if (subject instanceof Call(Value.InstanceCall call, Object caller)) {
            if (value instanceof Value.This) {
                return this.evaluate(call.receiver(), caller);
            }
            if (value instanceof Value.Parameter(int index)) {
                return this.evaluate(call.args().get(index), caller);
            }
        }

        if (value instanceof Value.Constructed constructed && this.isModClass(constructed.className())) {
            return new ClientObject(constructed.className(), this.fields(this.vm.summarize(constructed), subject));
        }
        if (value instanceof Value.InstanceCall call && this.evaluate(call.receiver(), subject) instanceof ClientObject) {
            Summary method = this.summarize(call, subject);
            if (method == null || method.returned() == null) {
                throw new UnsupportedOperationException("Can't read " + call);
            }
            return this.evaluate(method.returned(), new Call(call, subject));
        }
        return super.evaluate(value, subject);
    }

    private boolean isModClass(@NotNull String className) {
        String file = className.replace('.', '/') + ".class";
        return !file.startsWith(MINECRAFT) && this.context.classLoader().findResource(file) != null;
    }

    /**
     * Gets the fields that a method or constructor assigns on its object.
     *
     * @param method the summary of the method
     * @param subject what to evaluate the summary in
     * @return the values that could be evaluated, by the name of their field
     */
    @NotNull
    Map<String, Object> fields(@Nullable Summary method, @NotNull Object subject) {
        Map<String, Object> fields = new HashMap<>();
        for (Summary.Assignment assignment : method == null ? List.<Summary.Assignment>of() : method.assignments()) {
            if (assignment.target() instanceof Value.This) {
                try {
                    fields.put(assignment.field(), this.evaluate(assignment.value(), subject));
                } catch (RuntimeException | LinkageError ignored) {
                    // Most fields don't matter, and those that do are missed where they are read
                }
            }
        }
        return fields;
    }

    /**
     * Summarizes a method without arguments, or one that every screen has.
     *
     * @param className the name of the class
     * @param method the name of the method
     * @return the summary, or {@code null} if the mod doesn't have the method
     */
    @Nullable
    Summary summarize(@NotNull String className, @NotNull String method) {
        return this.vm.summarize(className, method, null);
    }

    /**
     * Summarizes a constructor.
     *
     * @param constructed the call of the constructor
     * @return the summary, or {@code null} if it can't be read
     */
    @Nullable
    Summary summarize(@NotNull Value.Constructed constructed) {
        return this.vm.summarize(constructed);
    }

    /**
     * Summarizes the method that a call runs.
     *
     * @param call the call
     * @param subject what the call is evaluated in
     * @return the summary, or {@code null} if the mod doesn't have the method
     */
    @Nullable
    Summary summarize(@NotNull Value.InstanceCall call, @NotNull Object subject) {
        String owner = this.evaluate(call.receiver(), subject) instanceof ClientObject object ? object.type() : call.className();
        ClassModel type = this.isModClass(owner) ? ModClasses.read(this.context, owner.replace('.', '/')) : null;
        while (type != null) {
            for (MethodModel method : type.methods()) {
                if (method.methodName().equalsString(call.methodName()) && method.methodTypeSymbol().parameterCount() == call.args().size()
                        && !method.flags().has(AccessFlag.BRIDGE) && !method.flags().has(AccessFlag.ABSTRACT)) {
                    return this.vm.summarize(owner, call.methodName(), method.methodType().stringValue());
                }
            }
            type = type.superclass().map(ClassEntry::asInternalName).filter(this::isModClass)
                    .map(superclass -> ModClasses.read(this.context, superclass)).orElse(null);
        }
        return null;
    }
}
