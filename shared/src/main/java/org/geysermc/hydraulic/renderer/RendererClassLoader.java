package org.geysermc.hydraulic.renderer;

import org.geysermc.hydraulic.client.AccessOpener;
import org.geysermc.hydraulic.client.ClientClassLoader;
import org.geysermc.hydraulic.client.VanillaClasses;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Type;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Set;

/**
 * Loads the renderers of vanilla and mods, and the classes of the client they draw with. Textures are only known by
 * their name, and nothing gets to the screen.
 */
final class RendererClassLoader extends ClientClassLoader {
    private static final String RENDERER = CLIENT + "renderer/";
    private static final String BLAZE3D = "com/mojang/blaze3d/";
    private static final String HYDRAULIC = Type.getInternalName(RendererClassLoader.class).replace(RendererClassLoader.class.getSimpleName(), "");
    // Where mods keep classes that only the client needs, which refer to each other
    private static final String CLIENT_PACKAGE = "/client/";
    // Hydraulic's own classes that use the client's
    private static final String DRAWING = HYDRAULIC + "client/";

    private static final Map<String, String> REPLACEMENTS = Map.of(
            RENDERER + "rendertype/RenderType", DRAWING + "DrawnTexture",
            RENDERER + "texture/TextureAtlasSprite", DRAWING + "DrawnSprite"
    );
    // Nothing these are asked to do can be drawn, so calls to them are taken out
    private static final Set<String> LEFT_OUT = Set.of(
            RENDERER + "PlayerSkinRenderCache",
            RENDERER + "RenderPipelines",
            RENDERER + "block/BlockModelResolver",
            RENDERER + "blockentity/BlockEntityRenderDispatcher",
            RENDERER + "entity/EntityRenderDispatcher",
            RENDERER + "item/ItemModelResolver"
    );

    private final VanillaClasses vanilla;

    /**
     * @param vanilla the classes of vanilla's client
     */
    RendererClassLoader(@NotNull VanillaClasses vanilla) {
        this.vanilla = vanilla;
    }

    @Override
    protected byte @Nullable [] read(@NotNull String name) {
        if (name.startsWith(CLIENT) || name.startsWith(BLAZE3D)) {
            return LEFT_OUT.contains(name) ? null : this.vanilla.get(name);
        }
        if (name.startsWith("java/") || name.startsWith("com/mojang/") || name.startsWith(HYDRAULIC) && !name.startsWith(DRAWING)) {
            return null;
        }

        try (InputStream stream = this.getParent().getResourceAsStream(name + ".class")) {
            return stream == null ? null : stream.readAllBytes();
        } catch (IOException e) {
            return null;
        }
    }

    @Override
    protected boolean usesClientCode(@NotNull String name, byte @NotNull [] bytes) {
        if (name.startsWith(CLIENT) || name.startsWith(BLAZE3D) || name.startsWith(DRAWING)) {
            return true;
        }

        // A class inside another one can only get at it when both come from the same loader
        int nested = name.indexOf('$');
        byte[] outer = nested < 0 ? null : this.read(name.substring(0, nested));
        byte[] checked = outer == null ? bytes : outer;
        return (name.contains(CLIENT_PACKAGE) || this.isForClient(checked)) && !this.isShared(checked);
    }

    /**
     * Checks whether a class of a mod or anything it extends uses the client.
     */
    private boolean isForClient(byte @NotNull [] bytes) {
        for (byte[] current = bytes; current != null; ) {
            if (mentions(current, CLIENT) || mentions(current, BLAZE3D) || isClientOnly(current)) {
                return true;
            }

            String superName = new ClassReader(current).getSuperName();
            current = superName == null || superName.startsWith("net/minecraft/") ? null : this.read(superName);
        }
        return false;
    }

    /**
     * Checks whether the server has objects of a class that a renderer could be given, e.g. as it is a block. Those
     * have to stay the same class even if some of their methods are only for the client.
     */
    private boolean isShared(byte @NotNull [] bytes) {
        for (byte[] current = bytes; current != null; ) {
            String superName = new ClassReader(current).getSuperName();
            if (superName == null) {
                return false;
            } else if (superName.startsWith("net/minecraft/")) {
                return !superName.startsWith(CLIENT);
            }
            current = this.read(superName);
        }
        return false;
    }

    @Override
    @NotNull
    protected String replacement(@NotNull String name) {
        return REPLACEMENTS.getOrDefault(name, name);
    }

    @Override
    protected boolean hasMember(@NotNull String owner, @NotNull String name, @NotNull String descriptor) {
        try {
            return declares(Class.forName(REPLACEMENTS.get(owner).replace('/', '.'), false, this), name, descriptor);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    @NotNull
    protected ClassVisitor prepare(@NotNull String name, @NotNull ClassVisitor next) {
        if (name.equals(RENDERER + "rendertype/RenderTypes")) {
            return new RenderTypesVisitor(next, DRAWING + "DrawnTexture");
        }
        return name.startsWith(CLIENT) || name.startsWith(BLAZE3D) ? new AccessOpener(next) : next;
    }
}
