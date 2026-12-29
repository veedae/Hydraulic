package org.geysermc.hydraulic.particle.client;

import net.minecraft.world.level.Level;
import org.geysermc.hydraulic.client.AccessOpener;
import org.geysermc.hydraulic.client.ClientClassLoader;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Type;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Loads the particles of mods, and those of vanilla they build on. They live in the server's own level, and draw to
 * Hydraulic instead of the screen.
 */
final class ParticleClassLoader extends ClientClassLoader {
    static final String PARTICLES = CLIENT + "particle/";

    private static final String QUAD_PARTICLE = PARTICLES + "SingleQuadParticle";
    // Shared with the server, so these always have to come from there
    private static final String HYDRAULIC = Type.getInternalName(ParticleClassLoader.class).replace(ParticleClassLoader.class.getSimpleName(), "");
    private static final Map<String, Class<?>> REPLACEMENTS = Map.of(
            CLIENT + "multiplayer/ClientLevel", Level.class,
            CLIENT + "Camera", ParticleCamera.class,
            CLIENT + "renderer/texture/TextureAtlasSprite", ParticleSprite.class,
            CLIENT + "renderer/state/level/QuadParticleRenderState", ParticleQuads.class,
            QUAD_PARTICLE + "$Layer", ParticleLayer.class
    );

    private final Function<String, byte[]> vanilla;

    /**
     * @param vanilla gets the file of one of vanilla's particle classes, or null if there is no such class
     */
    ParticleClassLoader(@NotNull Function<String, byte @Nullable []> vanilla) {
        this.vanilla = vanilla;
    }

    @Override
    protected byte @Nullable [] read(@NotNull String name) {
        if (name.startsWith(PARTICLES)) {
            return this.vanilla.apply(name);
        }
        if (name.startsWith("java/") || name.startsWith("com/mojang/") || name.startsWith(CLIENT) || name.startsWith(HYDRAULIC)) {
            return null;
        }

        try (InputStream stream = this.getParent().getResourceAsStream(name + ".class")) {
            return stream == null ? null : stream.readAllBytes();
        } catch (IOException e) {
            return null;
        }
    }

    // A class inside one that uses client code can only get at it when both come from the same loader
    @Override
    protected boolean usesClientCode(@NotNull String name, byte @NotNull [] bytes) {
        if (mentions(bytes, CLIENT)) {
            return true;
        }

        int nested = name.indexOf('$');
        byte[] outer = nested < 0 ? null : this.read(name.substring(0, nested));
        return outer != null && mentions(outer, CLIENT);
    }

    @Override
    @NotNull
    protected String replacement(@NotNull String name) {
        Class<?> replacement = REPLACEMENTS.get(name);
        return replacement == null ? name : Type.getInternalName(replacement);
    }

    @Override
    protected boolean hasMember(@NotNull String owner, @NotNull String name, @NotNull String descriptor) {
        return declares(REPLACEMENTS.get(owner), name, descriptor);
    }

    @Override
    @NotNull
    protected ClassVisitor prepare(@NotNull String name, @NotNull ClassVisitor next) {
        return name.startsWith(PARTICLES) ? new VanillaParticle(next) : next;
    }

    /**
     * Lets Hydraulic use the particles.
     */
    private static final class VanillaParticle extends AccessOpener {
        private VanillaParticle(ClassVisitor next) {
            super(next);
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            if (name.equals(QUAD_PARTICLE)) {
                interfaces = Stream.concat(Arrays.stream(interfaces), Stream.of(Type.getInternalName(ClientParticle.class))).toArray(String[]::new);
            }
            super.visit(version, access, name, signature, superName, interfaces);
        }
    }
}
