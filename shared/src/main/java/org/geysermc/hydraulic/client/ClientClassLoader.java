package org.geysermc.hydraulic.client;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads classes that use client code on a server, just well enough to run them. Some of the client's classes are
 * replaced with Hydraulic's own, and any other client code is taken out. Everything else comes from the server.
 */
public abstract class ClientClassLoader extends ClassLoader {
    protected static final String CLIENT = "net/minecraft/client/";
    static final String OBJECT = "java/lang/Object";

    // A development environment has these, but a server doesn't
    private static final List<String> CLIENT_PACKAGES = List.of(CLIENT, "com/mojang/blaze3d/", "com/mojang/renderpearl/");

    private final Map<String, Boolean> missing = new HashMap<>();

    protected ClientClassLoader() {
        super(ClientClassLoader.class.getClassLoader());
    }

    /**
     * Reads the file of a class this loader could have to take client code out of.
     *
     * @param name the internal name of the class
     * @return the class file, or null if the class isn't there or is always left to the server
     */
    protected abstract byte @Nullable [] read(@NotNull String name);

    /**
     * Checks whether a class uses client code that this loader has to take out or replace.
     *
     * @param name the internal name of the class
     * @param bytes the file of the class
     * @return whether it does
     */
    protected abstract boolean usesClientCode(@NotNull String name, byte @NotNull [] bytes);

    /**
     * Gets the class that takes the place of one of the client's.
     *
     * @param name the internal name of a class
     * @return the internal name of the class to use for it, which is the same one if it isn't replaced
     */
    @NotNull
    protected abstract String replacement(@NotNull String name);

    /**
     * Checks whether a replaced class has a member, as those only have the ones that are needed.
     *
     * @param owner the internal name of the class
     * @param name the name of the method or field
     * @param descriptor its descriptor, with the replaced classes in it
     * @return whether it can be used
     */
    protected boolean hasMember(@NotNull String owner, @NotNull String name, @NotNull String descriptor) {
        return true;
    }

    /**
     * Gets what answers a call to a static method of a class that is missing.
     *
     * @param owner the internal name of the class
     * @param returned the internal name of the class it returns, or null if it doesn't return an object
     * @return the bootstrap method to link the call with, or null to return nothing from it
     */
    @Nullable
    protected Handle factory(@NotNull String owner, @Nullable String returned) {
        return null;
    }

    /**
     * Changes a class before its client code is taken out.
     *
     * @param name the internal name of the class
     * @param next the visitor to pass the class on to
     * @return the visitor to read the class with
     */
    @NotNull
    protected ClassVisitor prepare(@NotNull String name, @NotNull ClassVisitor next) {
        return next;
    }

    @Override
    protected final Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        synchronized (this.getClassLoadingLock(name)) {
            Class<?> loaded = this.findLoadedClass(name);
            if (loaded != null) {
                return loaded;
            }

            String internalName = name.replace('.', '/');
            byte[] bytes = this.read(internalName);
            if (bytes == null || !this.usesClientCode(internalName, bytes)) {
                return super.loadClass(name, resolve);
            }

            bytes = this.adapt(internalName, bytes);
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
    final boolean isMissing(@NotNull String type) {
        String name = type.startsWith("[") ? type.substring(type.lastIndexOf('[') + 1).replaceAll("^L|;$", "") : type;
        if (this.isReplaced(name) || type.startsWith("[") && !type.endsWith(";")) {
            return false;
        }

        Boolean known = this.missing.get(name);
        if (known == null) {
            byte[] bytes = this.read(name);
            known = bytes == null
                    ? CLIENT_PACKAGES.stream().anyMatch(name::startsWith) || this.getParent().getResource(name + ".class") == null
                    : !this.usesClientCode(name, bytes) && this.isMissing(new ClassReader(bytes).getSuperName());
            this.missing.put(name, known);
        }
        return known;
    }

    final boolean isReplaced(@NotNull String name) {
        return !this.replacement(name).equals(name);
    }

    /**
     * Checks whether this loader takes client code out of a class, rather than leaving it to the server.
     *
     * @param name the internal name of the class
     * @return whether it does
     */
    final boolean adapts(@NotNull String name) {
        byte[] bytes = this.read(name);
        return bytes != null && this.usesClientCode(name, bytes);
    }

    /**
     * Checks whether a class file mentions a package or class.
     *
     * @param bytes the class file
     * @param name the internal name to look for
     * @return whether it does
     */
    protected static boolean mentions(byte @NotNull [] bytes, @NotNull String name) {
        // Names are kept as they are in a class file, so there is no need to parse it
        return new String(bytes, StandardCharsets.ISO_8859_1).contains(name);
    }

    private byte[] adapt(String name, byte[] bytes) {
        ClassWriter writer = new ClassWriter(0);
        Remapper remapper = new Remapper(MissingCodeRemover.API) {
            @Override
            public String map(String name) {
                return ClientClassLoader.this.isMissing(name) ? OBJECT : ClientClassLoader.this.replacement(name);
            }
        };
        ClassVisitor remover = new MissingCodeRemover(new ClassRemapper(writer, remapper), this, remapper);
        new ClassReader(bytes).accept(this.prepare(name, remover), 0);
        return writer.toByteArray();
    }
}
