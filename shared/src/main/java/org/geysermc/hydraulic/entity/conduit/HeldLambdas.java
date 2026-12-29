package org.geysermc.hydraulic.entity.conduit;

import org.geysermc.conduit.shaded.org.objectweb.asm.Opcodes;
import org.geysermc.conduit.shaded.org.objectweb.asm.Type;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.ClassNode;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.FieldInsnNode;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.MethodInsnNode;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.MethodNode;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.VarInsnNode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

/**
 * Finds the methods that hand something to a lambda their object holds, such as a mod's own registry helpers.
 */
public final class HeldLambdas {
    private HeldLambdas() {
    }

    /**
     * Checks a method by its own instructions alone.
     *
     * @param method the method
     * @param classes looks up a class by its internal name, giving {@code null} for those of Java itself
     * @return whether it calls a lambda held in one of its object's fields
     */
    public static boolean areCalledBy(@NotNull MethodNode method, @NotNull Function<String, @Nullable ClassNode> classes) {
        Set<String> held = new HashSet<>();
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof FieldInsnNode field && readsOwnField(field)) {
                held.add(Type.getType(field.desc).getInternalName());
            } else if (instruction instanceof MethodInsnNode call && call.getOpcode() == Opcodes.INVOKEINTERFACE && held.contains(call.owner)
                    && Type.getReturnType(call.desc) == Type.VOID_TYPE && isFunctional(call.owner, classes)) {
                return true;
            }
        }

        return false;
    }

    private static boolean readsOwnField(FieldInsnNode field) {
        return field.getOpcode() == Opcodes.GETFIELD && field.getPrevious() instanceof VarInsnNode load && load.var == 0;
    }

    private static boolean isFunctional(String name, Function<String, @Nullable ClassNode> classes) {
        return name.startsWith("java/util/function/") || name.equals("java/lang/Runnable") || abstractMethods(name, classes) == 1;
    }

    private static long abstractMethods(String name, Function<String, @Nullable ClassNode> classes) {
        ClassNode node = classes.apply(name);
        if (node == null) {
            return 0;
        }

        long own = node.methods.stream().filter(method -> (method.access & Opcodes.ACC_ABSTRACT) != 0).count();
        return own + node.interfaces.stream().mapToLong(parent -> abstractMethods(parent, classes)).sum();
    }
}
