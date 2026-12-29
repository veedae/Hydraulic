package org.geysermc.hydraulic.particle.client;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Takes the place of the client's {@code SingleQuadParticle.Layer} in the code of particles, as the real one needs the
 * client's rendering code. Bedrock draws every particle the same way, so it doesn't matter which one is used.
 *
 * @param translucent whether particles in the layer can be partly transparent
 * @param textureAtlasLocation the atlas the particles' textures are in
 * @param pipeline how they are drawn, which is taken out on a server
 * @param oitPipelineSet how they are drawn with order independent transparency, which is taken out on a server
 */
public record ParticleLayer(boolean translucent, @Nullable Identifier textureAtlasLocation, @Nullable Object pipeline, @Nullable Object oitPipelineSet) {
    public static final ParticleLayer OPAQUE_TERRAIN = new ParticleLayer(false, null, null);
    public static final ParticleLayer TRANSLUCENT_TERRAIN = new ParticleLayer(true, null, null);
    public static final ParticleLayer OPAQUE_ITEMS = new ParticleLayer(false, null, null);
    public static final ParticleLayer TRANSLUCENT_ITEMS = new ParticleLayer(true, null, null);
    public static final ParticleLayer OPAQUE = new ParticleLayer(false, null, null);
    public static final ParticleLayer TRANSLUCENT = new ParticleLayer(true, null, null);

    public ParticleLayer(boolean translucent, @Nullable Identifier textureAtlasLocation, @Nullable Object pipeline) {
        this(translucent, textureAtlasLocation, pipeline, null);
    }

    @NotNull
    public static ParticleLayer bySprite(@Nullable ParticleSprite sprite) {
        return TRANSLUCENT;
    }
}
