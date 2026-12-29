package org.geysermc.hydraulic.mixin.conduit;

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
     * How many helpers calling each other are followed, the same as Conduit does to find what a static method registers.
     */
    @Unique
    private static final int MAX_HELPERS = 4;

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
    private Opaque opaque;

    @Shadow
    private Value evaluate(String owner, String name, String desc, Value receiver, List<Value> args) {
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
     * Follows calls to the helper methods of the class that registers something.
     */
    @WrapOperation(
            method = "step",
            at = @At(value = "INVOKE", target = "Ljava/util/Deque;push(Ljava/lang/Object;)V")
    )
    private void followHelper(Deque<Value> stack, Object value, Operation<Void> original, @Local(argsOnly = true) AbstractInsnNode instruction) {
        Value returned = null;
        if (instruction instanceof MethodInsnNode method && value instanceof Value.InstanceCall(String owner, String name, Value.Unknown(String receiver), List<Value> args)
                && receiver.equals("this") && this.helpers < MAX_HELPERS) {
            this.helpers++;
            try {
                returned = this.evaluate(owner, name, method.desc, null, args);
            } finally {
                this.helpers--;
            }
        }

        original.call(stack, returned == null ? value : returned);
    }
}
