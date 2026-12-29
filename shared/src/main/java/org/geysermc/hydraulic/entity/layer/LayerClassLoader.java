package org.geysermc.hydraulic.entity.layer;

import org.geysermc.hydraulic.client.ClientClassLoader;
import org.geysermc.hydraulic.entity.layer.geom.LayerDefinition;
import org.geysermc.hydraulic.entity.layer.geom.MeshDefinition;
import org.geysermc.hydraulic.entity.layer.geom.PartDefinition;
import org.geysermc.hydraulic.entity.vanilla.VanillaModels;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.Remapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loads the classes of a mod that build its entity models, with the geometry classes they use replaced with
 * Hydraulic's own.
 */
final class LayerClassLoader extends ClientClassLoader {
    private static final String GEOMETRY_PACKAGE = CLIENT + "model/geom/";
    private static final Pattern GEOMETRY = Pattern.compile("net/minecraft/client/model/(?:geom/(?:builders/)?)?"
            + "(BabyModelTransform|PartNames|PartPose|CubeDeformation|CubeListBuilder|PartDefinition|MeshDefinition|MeshTransformer|LayerDefinition)");
    private static final String GEOMETRY_REPLACEMENT = PartDefinition.class.getPackageName().replace('.', '/') + "/$1";
    private static final Handle VANILLA_FACTORY = new Handle(Opcodes.H_INVOKESTATIC, Type.getInternalName(VanillaFactories.class), "bootstrap",
            "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/String;)Ljava/lang/invoke/CallSite;", false);

    private static final Remapper REMAPPER = new Remapper(Opcodes.ASM9) {
        @Override
        public String map(String name) {
            return geometry(name);
        }
    };

    private final ClassLoader mod;

    /**
     * @param mod the loader that has the mod's files
     */
    LayerClassLoader(@NotNull ClassLoader mod) {
        this.mod = mod;
    }

    @Override
    protected byte @Nullable [] read(@NotNull String name) {
        if (name.startsWith("java/") || name.startsWith(CLIENT)) {
            return null;
        }

        try (InputStream stream = this.mod.getResourceAsStream(name + ".class")) {
            return stream == null ? null : stream.readAllBytes();
        } catch (IOException e) {
            return null;
        }
    }

    // A class can only get at the classes inside it when both come from the same loader
    @Override
    protected boolean usesClientCode(@NotNull String name, byte @NotNull [] bytes) {
        int nested = name.indexOf('$');
        byte[] outer = nested < 0 ? null : this.read(name.substring(0, nested));
        return mentions(outer == null ? bytes : outer, GEOMETRY_PACKAGE);
    }

    @Override
    @Nullable
    protected Handle factory(@NotNull String owner, @Nullable String returned) {
        return VanillaModels.isModelClass(owner)
                && (Type.getInternalName(MeshDefinition.class).equals(returned) || Type.getInternalName(LayerDefinition.class).equals(returned))
                ? VANILLA_FACTORY : null;
    }

    /**
     * Finds a method of a class by its name and how many parameters it has. Java's own reflection would load what every
     * other method of the class uses as well, which can clash with what other loaders have.
     *
     * @param owner the internal name of the class
     * @param name the name of the method
     * @param parameters how many parameters it has
     * @return the descriptor it has once loaded, or null if there is none
     */
    @Nullable
    String descriptor(@NotNull String owner, @NotNull String name, int parameters) {
        byte[] bytes = this.read(owner);
        if (bytes == null) {
            return null;
        }

        String[] found = new String[1];
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String method, String descriptor, String signature, String[] exceptions) {
                if (found[0] == null && method.equals(name) && Type.getArgumentCount(descriptor) == parameters && (access & Opcodes.ACC_STATIC) != 0) {
                    found[0] = REMAPPER.mapMethodDesc(descriptor);
                }
                return null;
            }
        }, ClassReader.SKIP_CODE);
        return found[0];
    }

    @Override
    @NotNull
    protected String replacement(@NotNull String name) {
        return geometry(name);
    }

    // Libraries can add methods to vanilla's classes, which are named after the library
    @Override
    protected boolean hasMember(@NotNull String owner, @NotNull String name, @NotNull String descriptor) {
        if (!name.contains("$")) {
            return true;
        }

        try {
            return declares(Class.forName(geometry(owner).replace('/', '.'), false, this), name, descriptor);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Checks whether a class is one that vanilla builds entity models with, and Hydraulic has its own of.
     *
     * @param name the internal name of a class
     * @return whether it is
     */
    static boolean isGeometry(@NotNull String name) {
        return GEOMETRY.matcher(name).matches();
    }

    /**
     * Gets the class of Hydraulic's that takes the place of a geometry class.
     *
     * @param name the internal name of a class
     * @return the internal name of the class to use for it, which is the same one if it isn't a geometry class
     */
    @NotNull
    static String geometry(@NotNull String name) {
        Matcher matcher = GEOMETRY.matcher(name);
        return matcher.matches() ? matcher.replaceFirst(GEOMETRY_REPLACEMENT) : name;
    }
}
