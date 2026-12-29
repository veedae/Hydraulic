package org.geysermc.hydraulic.client;

import org.jetbrains.annotations.NotNull;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Makes one of vanilla's classes public, as the mods that need it to be can't change it in a {@link ClientClassLoader}.
 */
public class AccessOpener extends ClassVisitor {
    /**
     * @param next the visitor to pass the class on to
     */
    public AccessOpener(@NotNull ClassVisitor next) {
        super(MissingCodeRemover.API, next);
    }

    @Override
    public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
        super.visit(version, open(access), name, signature, superName, interfaces);
    }

    @Override
    public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
        return super.visitField(open(access & ~Opcodes.ACC_PRIVATE), name, descriptor, signature, value);
    }

    @Override
    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
        if (name.equals("<init>")) {
            access &= ~Opcodes.ACC_PRIVATE;
        }
        return super.visitMethod(open(access), name, descriptor, signature, exceptions);
    }

    // Private methods stay so, as those of other classes with the same name would replace them otherwise
    private static int open(int access) {
        return (access & Opcodes.ACC_PRIVATE) == 0 ? access & ~Opcodes.ACC_PROTECTED | Opcodes.ACC_PUBLIC : access;
    }
}
