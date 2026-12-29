package org.geysermc.hydraulic.entity.layer;

import org.geysermc.hydraulic.entity.layer.geom.PartDefinition;
import org.jetbrains.annotations.NotNull;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loads the classes of a mod that build its entity models on a server, just well enough to run that code. The
 * geometry classes they use are replaced with Hydraulic's own, and any other client code is taken out. Everything
 * else comes from the server.
 */
final class LayerClassLoader extends ClassLoader {
    static final String OBJECT = "java/lang/Object";

    private static final String CLIENT = "net/minecraft/client/";
    private static final String GEOMETRY_PACKAGE = CLIENT + "model/geom/";
    private static final Pattern GEOMETRY = Pattern.compile("net/minecraft/client/model/(?:geom/(?:builders/)?)?"
            + "(BabyModelTransform|PartNames|PartPose|CubeDeformation|CubeListBuilder|PartDefinition|MeshDefinition|MeshTransformer|LayerDefinition)");
    private static final String GEOMETRY_REPLACEMENT = PartDefinition.class.getPackageName().replace('.', '/') + "/$1";

    private final ClassLoader mod;
    private final Map<String, Boolean> missing = new HashMap<>();

    /**
     * @param mod the loader that has the mod's files
     */
    LayerClassLoader(@NotNull ClassLoader mod) {
        super(LayerClassLoader.class.getClassLoader());
        this.mod = mod;
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        synchronized (this.getClassLoadingLock(name)) {
            Class<?> loaded = this.findLoadedClass(name);
            if (loaded != null) {
                return loaded;
            }

            String internalName = name.replace('.', '/');
            byte[] bytes = this.read(internalName);
            if (bytes == null || !this.usesGeometry(internalName, bytes)) {
                return super.loadClass(name, resolve);
            }

            bytes = this.adapt(bytes);
            return this.defineClass(name, bytes, 0, bytes.length);
        }
    }

    /**
     * Checks whether a class can't be used on a server, as it or a class it extends isn't there. The ones Hydraulic
     * replaces can be used, and so can those this loader takes client code out of.
     *
     * @param type the internal name of the class, or the descriptor of an array of it
     * @return whether it is missing
     */
    boolean isMissing(@NotNull String type) {
        String name = type.startsWith("[") ? type.substring(type.lastIndexOf('[') + 1).replaceAll("^L|;$", "") : type;
        if (isGeometry(name) || type.startsWith("[") && !type.endsWith(";")) {
            return false;
        }

        Boolean known = this.missing.get(name);
        if (known == null) {
            byte[] bytes = this.read(name);
            known = bytes == null
                    ? name.startsWith(CLIENT) || this.getParent().getResource(name + ".class") == null
                    : !this.usesGeometry(name, bytes) && this.isMissing(new ClassReader(bytes).getSuperName());
            this.missing.put(name, known);
        }
        return known;
    }

    /**
     * Checks whether this loader takes client code out of a class, rather than leaving it to the server.
     *
     * @param name the internal name of the class
     * @return whether it does
     */
    boolean adapts(@NotNull String name) {
        byte[] bytes = this.read(name);
        return bytes != null && this.usesGeometry(name, bytes);
    }

    private byte[] read(String name) {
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
    private boolean usesGeometry(String name, byte[] bytes) {
        int nested = name.indexOf('$');
        byte[] outer = nested < 0 ? null : this.read(name.substring(0, nested));
        // Names are kept as they are in a class file, so there is no need to parse it
        return new String(outer == null ? bytes : outer, StandardCharsets.ISO_8859_1).contains(GEOMETRY_PACKAGE);
    }

    private byte[] adapt(byte[] bytes) {
        ClassWriter writer = new ClassWriter(0);
        Remapper remapper = new Remapper(MissingCodeRemover.API) {
            @Override
            public String map(String name) {
                return LayerClassLoader.this.isMissing(name) ? OBJECT : replacement(name);
            }
        };
        ClassVisitor visitor = new MissingCodeRemover(new ClassRemapper(writer, remapper), this, remapper);
        new ClassReader(bytes).accept(visitor, 0);
        return writer.toByteArray();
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
    static String replacement(@NotNull String name) {
        Matcher matcher = GEOMETRY.matcher(name);
        return matcher.matches() ? matcher.replaceFirst(GEOMETRY_REPLACEMENT) : name;
    }
}
