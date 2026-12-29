package org.geysermc.hydraulic.renderer;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * Makes the methods of the client's {@code RenderTypes} only return the texture they are given.
 */
final class RenderTypesVisitor extends ClassVisitor {
    private static final String IDENTIFIER = Type.getDescriptor(Identifier.class);

    private final String texture;

    /**
     * @param next the visitor to pass the class on to
     * @param texture the internal name of the class to return, which has a constructor with the texture
     */
    RenderTypesVisitor(@NotNull ClassVisitor next, @NotNull String texture) {
        super(Opcodes.ASM9, next);
        this.texture = texture;
    }

    @Override
    public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
        return null;
    }

    @Override
    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
        if ((access & Opcodes.ACC_PUBLIC) == 0 || (access & Opcodes.ACC_STATIC) == 0) {
            return null;
        }

        MethodVisitor method = super.visitMethod(access, name, descriptor, null, null);
        method.visitCode();
        method.visitTypeInsn(Opcodes.NEW, this.texture);
        method.visitInsn(Opcodes.DUP);
        Type[] arguments = Type.getArgumentTypes(descriptor);
        // The texture always comes first
        if (arguments.length > 0 && arguments[0].getDescriptor().equals(IDENTIFIER)) {
            method.visitVarInsn(Opcodes.ALOAD, 0);
        } else {
            method.visitInsn(Opcodes.ACONST_NULL);
        }
        method.visitMethodInsn(Opcodes.INVOKESPECIAL, this.texture, "<init>", "(" + IDENTIFIER + ")V", false);
        method.visitInsn(Opcodes.ARETURN);
        method.visitMaxs(3, Type.getArgumentsAndReturnSizes(descriptor) >> 2);
        method.visitEnd();
        return null;
    }
}
