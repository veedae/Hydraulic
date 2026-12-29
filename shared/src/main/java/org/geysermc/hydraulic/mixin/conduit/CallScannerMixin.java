package org.geysermc.hydraulic.mixin.conduit;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.geysermc.conduit.asm.CallScanner;
import org.geysermc.conduit.asm.ConduitClassLoader;
import org.geysermc.conduit.asm.Opaque;
import org.geysermc.conduit.asm.Summarizer;
import org.geysermc.conduit.shaded.org.objectweb.asm.Opcodes;
import org.geysermc.conduit.shaded.org.objectweb.asm.Type;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.ClassNode;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.FieldInsnNode;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.MethodInsnNode;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.MethodNode;
import org.geysermc.hydraulic.entity.conduit.HeldLambdas;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Follows what mods do with objects of their own while registering things, which Conduit only does for static methods.
 */
@Mixin(value = CallScanner.class, remap = false)
public abstract class CallScannerMixin {
    /**
     * How many calls deep helpers are followed, the same as Conduit does to find what a static method registers.
     */
    @Unique
    private static final int MAX_DEPTH = 4;

    @Unique
    private static final String PARTICLE_TYPE = "ParticleType";

    @Unique
    private int helpers;

    /**
     * What the constructors of the objects whose fields were read do, by object as comparing what they were created with can be slow.
     */
    @Unique
    private final Map<Value.Constructed, Summary> constructors = new IdentityHashMap<>();

    @Shadow
    @Final
    private ConduitClassLoader loader;

    @Shadow
    @Final
    private CallScanner.Predicate predicate;

    @Shadow
    private Opaque opaque;

    @Shadow
    private Value evaluate(String owner, String name, String desc, Value receiver, List<Value> args) {
        throw new AssertionError();
    }

    @Shadow
    private void invokeLambda(Value.Lambda lambda, List<Value> args) {
        throw new AssertionError();
    }

    @Shadow
    private boolean reachesMatch(String owner, String name, String desc, int depth) {
        throw new AssertionError();
    }

    @Shadow
    private ClassNode resolveClass(String name) {
        throw new AssertionError();
    }

    /**
     * Leaves out methods that call something other than a lambda, as only what a lambda does is looked at.
     * Following everything they do can take forever for parsers, which mods such as WorldEdit come with.
     */
    @WrapOperation(
            method = "isForwarder",
            at = @At(value = "INVOKE", target = "Lorg/geysermc/conduit/asm/CallScanner;readsFieldAndCallsInterface(Lorg/geysermc/conduit/shaded/org/objectweb/asm/tree/MethodNode;)Z")
    )
    private boolean callsHeldLambda(MethodNode method, Operation<Boolean> original) {
        return original.call(method) && HeldLambdas.areCalledBy(method, this::resolveClass);
    }

    /**
     * Includes the static initializers that register something themselves, which some mods run by loading the class.
     */
    @ModifyExpressionValue(
            method = "scanClass",
            at = @At(value = "INVOKE", target = "Ljava/lang/String;equals(Ljava/lang/Object;)Z")
    )
    private boolean skipInitializer(boolean isInitializer, @Local MethodNode method) {
        return isInitializer && Arrays.stream(method.instructions.toArray())
                .noneMatch(instruction -> instruction instanceof MethodInsnNode call && this.predicate.matches(call.owner, call.name, call.desc));
    }

    /**
     * Keeps the fields that hold particle types, rather than replacing them with how the type was created.
     * This includes suppliers and collections of them, which are only told apart by their generics.
     * Mods can create them before registering them, so nothing would tell them apart.
     */
    @ModifyReturnValue(method = "staticField", at = @At("RETURN"))
    private Value keepParticleType(Value value, String owner, String name) {
        return this.holdsParticleTypes(owner, name) ? new Value.Field(owner, name) : value;
    }

    @Unique
    private boolean holdsParticleTypes(String owner, String name) {
        ClassNode type = this.resolveClass(owner);
        return type != null && type.fields.stream()
                .anyMatch(field -> field.name.equals(name) && (field.signature == null ? field.desc : field.signature).contains(PARTICLE_TYPE));
    }

    /**
     * Remembers which collection a particle type is in, for mods that have their own kind of these.
     */
    @Inject(method = "step", at = @At("HEAD"), cancellable = true)
    private void readFromCollection(AbstractInsnNode instruction, Deque<Value> stack, Value[] locals, Map<String, Value> fieldsOut, CallbackInfo ci) {
        if (instruction.getOpcode() == Opcodes.GETFIELD && stack.peek() instanceof Value.Field(String owner, String name) && this.holdsParticleTypes(owner, name)) {
            FieldInsnNode field = (FieldInsnNode) instruction;
            stack.push(new Value.InstanceField(stack.pop(), field.owner, field.name));
            ci.cancel();
        }
    }

    /**
     * Reads the fields of objects a mod creates, such as enum constants that hold the names of what they register.
     */
    @Inject(method = "step", at = @At("HEAD"), cancellable = true)
    private void readField(AbstractInsnNode instruction, Deque<Value> stack, Value[] locals, Map<String, Value> fieldsOut, CallbackInfo ci) {
        if (instruction.getOpcode() != Opcodes.GETFIELD || !(stack.peek() instanceof Value.Constructed constructed)) {
            return;
        }

        FieldInsnNode field = (FieldInsnNode) instruction;
        Summary constructor = this.constructors.computeIfAbsent(constructed,
                _ -> new Summarizer(this.loader, this.opaque).summarize(constructed.className(), "<init>", null, constructed.args()));
        Value value = constructor == null ? null : constructor.assigned(new Value.This(), field.name);
        if (value != null) {
            stack.pop();
            stack.push(value);
            ci.cancel();
        }
    }

    /**
     * Follows methods that are given the means to register something, as mods for several platforms do in the code they share:
     * {@code registerRenderers(event::registerEntityRenderer)}.
     */
    @Inject(method = "step", at = @At("HEAD"))
    private void followRegistrar(AbstractInsnNode instruction, Deque<Value> stack, Value[] locals, Map<String, Value> fieldsOut, CallbackInfo ci) {
        if (!(instruction instanceof MethodInsnNode call) || call.name.equals("<init>")) {
            return;
        }

        boolean isStatic = call.getOpcode() == Opcodes.INVOKESTATIC;
        List<Value> operands = stack.stream().limit(Type.getArgumentCount(call.desc) + (isStatic ? 0 : 1)).toList().reversed();
        Value receiver = isStatic || operands.isEmpty() ? null : operands.getFirst();
        List<Value> args = receiver == null ? operands : operands.subList(1, operands.size());

        if (receiver instanceof Value.Lambda registrar) {
            this.invokeLambda(registrar, args);
        } else if (args.stream().anyMatch(this::registers) && !(isStatic && this.reachesMatch(call.owner, call.name, call.desc, MAX_DEPTH))) {
            this.evaluate(call.owner, call.name, call.desc, receiver, args);
        }
    }

    @Unique
    private boolean registers(Value value) {
        return value instanceof Value.Lambda lambda && lambda.implOwner() != null
                && (this.predicate.matches(lambda.implOwner(), lambda.implMethod(), lambda.implDescriptor())
                || this.reachesMatch(lambda.implOwner(), lambda.implMethod(), lambda.implDescriptor(), MAX_DEPTH));
    }

    /**
     * Follows calls to the helper methods of the class that registers something, and to those of an interface that is
     * implemented with a lambda, which libraries name what they register with.
     */
    @WrapOperation(
            method = "step",
            at = @At(value = "INVOKE", target = "Ljava/util/Deque;push(Ljava/lang/Object;)V")
    )
    private void followHelper(Deque<Value> stack, Object value, Operation<Void> original, @Local(argsOnly = true) AbstractInsnNode instruction) {
        Value returned = null;
        if (instruction instanceof MethodInsnNode method && value instanceof Value.InstanceCall call && this.helpers < MAX_DEPTH) {
            this.helpers++;
            try {
                returned = switch (call.receiver()) {
                    case Value.Unknown(String receiver) when receiver.equals("this") -> this.evaluate(call.className(), call.methodName(), method.desc, null, call.args());
                    case Value.Lambda lambda -> this.callLambda(lambda, method, call.args());
                    case null, default -> null;
                };
            } finally {
                this.helpers--;
            }
        }

        original.call(stack, returned == null ? value : returned);
    }

    @Unique
    private Value callLambda(Value.Lambda lambda, MethodInsnNode call, List<Value> args) {
        ClassNode type = call.owner.startsWith("java/") ? null : this.resolveClass(call.owner);
        MethodNode method = type == null ? null : type.methods.stream()
                .filter(declared -> declared.name.equals(call.name) && declared.desc.equals(call.desc))
                .findFirst()
                .orElse(null);
        if (method == null) {
            return null;
        } else if ((method.access & Opcodes.ACC_ABSTRACT) == 0) {
            return this.evaluate(call.owner, call.name, call.desc, lambda, args);
        }

        // Anything that takes more than what the lambda holds does more than name something
        return args.isEmpty() && lambda.implStatic() ? this.evaluate(lambda.implOwner(), lambda.implMethod(), lambda.implDescriptor(), null, lambda.captures()) : null;
    }
}
