package org.geysermc.hydraulic.client;

import org.jetbrains.annotations.NotNull;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.Remapper;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

/**
 * Takes out what a class can't do on a server, so that the rest of it still runs. Calls to classes that are missing
 * return nothing, and a class extending one that is missing only keeps its static members. Any other mention of a
 * missing class is left for {@link ClientClassLoader} to rename.
 */
final class MissingCodeRemover extends ClassVisitor {
    static final int API = Opcodes.ASM9;

    private static final Set<String> COLLECTIONS = Set.of("java/util/List", "java/util/Set", "java/util/Map");

    private final ClientClassLoader loader;
    private final Remapper remapper;
    private final Set<String> methods = new HashSet<>();
    private boolean onlyStatic;

    MissingCodeRemover(@NotNull ClassVisitor next, @NotNull ClientClassLoader loader, @NotNull Remapper remapper) {
        super(API, next);
        this.loader = loader;
        this.remapper = remapper;
    }

    @Override
    public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
        this.onlyStatic = this.loader.isMissing(superName);
        String[] present = Arrays.stream(interfaces).filter(type -> !this.loader.isMissing(type)).toArray(String[]::new);
        super.visit(version, access, name, null, this.onlyStatic ? ClientClassLoader.OBJECT : superName, this.onlyStatic ? null : present);
    }

    @Override
    public void visitInnerClass(String name, String outerName, String innerName, int access) {
        // Only describes the classes this one mentions, some of which are missing
    }

    @Override
    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
        // Methods that only differ in the missing classes they take become the same one
        if (this.onlyStatic && (access & Opcodes.ACC_STATIC) == 0 || !this.methods.add(name + this.remapper.mapMethodDesc(descriptor))) {
            return null;
        }

        return new Code(super.visitMethod(access, name, descriptor, null, null));
    }

    // Missing classes are only renamed in the classes the loader adapts, so members of others that mention one can't be found
    private boolean isUsable(String owner, String name, Type member) {
        if (this.loader.isMissing(owner)) {
            return false;
        }

        String descriptor = member.getDescriptor();
        String mapped = this.remapper.mapDesc(descriptor);
        return this.loader.isReplaced(owner)
                ? this.loader.hasMember(owner, name, mapped)
                : descriptor.equals(mapped) || this.loader.adapts(owner);
    }

    private final class Code extends MethodVisitor {
        // The classes of the objects that are being created, whose constructors are yet to be called
        private final Deque<String> creating = new ArrayDeque<>();

        private Code(MethodVisitor next) {
            super(API, next);
        }

        @Override
        public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
            boolean creates = name.equals("<init>") && owner.equals(this.creating.peek());
            if (creates) {
                this.creating.pop();
            }

            if (MissingCodeRemover.this.isUsable(owner, name, Type.getMethodType(descriptor))) {
                super.visitMethodInsn(opcode, owner, name, descriptor, isInterface);
                return;
            }

            Type returned = Type.getReturnType(descriptor);
            String returnedType = returned.getSort() == Type.OBJECT ? MissingCodeRemover.this.loader.replacement(returned.getInternalName()) : null;
            Handle factory = opcode == Opcodes.INVOKESTATIC ? MissingCodeRemover.this.loader.factory(owner, returnedType) : null;
            if (factory != null) {
                super.visitInvokeDynamicInsn(name, descriptor, factory, owner);
                return;
            }

            Type[] arguments = Type.getArgumentTypes(descriptor);
            for (int i = arguments.length - 1; i >= 0; i--) {
                this.pop(arguments[i]);
            }
            if (opcode != Opcodes.INVOKESTATIC) {
                super.visitInsn(Opcodes.POP);
            }
            this.pushNothing(returned);

            if (creates) {
                // The other reference to the object, which can't be used without calling its constructor
                super.visitInsn(Opcodes.POP);
                super.visitInsn(Opcodes.ACONST_NULL);
            }
        }

        @Override
        public void visitInvokeDynamicInsn(String name, String descriptor, Handle bootstrap, Object... arguments) {
            Type returned = Type.getReturnType(descriptor);
            if (returned.getSort() == Type.OBJECT && MissingCodeRemover.this.loader.isMissing(returned.getInternalName())) {
                Type[] captured = Type.getArgumentTypes(descriptor);
                for (int i = captured.length - 1; i >= 0; i--) {
                    this.pop(captured[i]);
                }
                this.pushNothing(returned);
                return;
            }

            super.visitInvokeDynamicInsn(name, descriptor, bootstrap, arguments);
        }

        @Override
        public void visitFieldInsn(int opcode, String owner, String name, String descriptor) {
            if (MissingCodeRemover.this.isUsable(owner, name, Type.getType(descriptor))) {
                super.visitFieldInsn(opcode, owner, name, descriptor);
                return;
            }

            Type type = Type.getType(descriptor);
            if (opcode == Opcodes.PUTFIELD || opcode == Opcodes.PUTSTATIC) {
                this.pop(type);
            }
            if (opcode == Opcodes.PUTFIELD || opcode == Opcodes.GETFIELD) {
                super.visitInsn(Opcodes.POP);
            }
            if (opcode == Opcodes.GETFIELD || opcode == Opcodes.GETSTATIC) {
                this.pushNothing(type);
            }
        }

        @Override
        public void visitTypeInsn(int opcode, String type) {
            if (!MissingCodeRemover.this.loader.isMissing(type)) {
                if (opcode == Opcodes.NEW) {
                    this.creating.push(type);
                }
                super.visitTypeInsn(opcode, type);
                return;
            }

            switch (opcode) {
                case Opcodes.NEW -> super.visitInsn(Opcodes.ACONST_NULL);
                case Opcodes.INSTANCEOF -> {
                    super.visitInsn(Opcodes.POP);
                    super.visitInsn(Opcodes.ICONST_0);
                }
                default -> super.visitTypeInsn(opcode, type);
            }
        }

        private void pop(Type type) {
            super.visitInsn(type.getSize() == 2 ? Opcodes.POP2 : Opcodes.POP);
        }

        private void pushNothing(Type type) {
            if (COLLECTIONS.contains(type.getInternalName())) {
                super.visitMethodInsn(Opcodes.INVOKESTATIC, type.getInternalName(), "of", "()" + type.getDescriptor(), true);
                return;
            }

            switch (type.getSort()) {
                case Type.VOID -> {
                }
                case Type.LONG -> super.visitInsn(Opcodes.LCONST_0);
                case Type.DOUBLE -> super.visitInsn(Opcodes.DCONST_0);
                case Type.FLOAT -> super.visitInsn(Opcodes.FCONST_0);
                case Type.OBJECT, Type.ARRAY -> super.visitInsn(Opcodes.ACONST_NULL);
                default -> super.visitInsn(Opcodes.ICONST_0);
            }
        }
    }
}
