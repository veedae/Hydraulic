package org.geysermc.hydraulic.renderer.client;

import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

/**
 * Takes the place of the client's {@code TextureAtlasSprite}. Each sprite has its own range of horizontal positions, to
 * tell which one was drawn.
 *
 * @param texture the texture, as used in models
 * @param index which sprite this is, starting at 1
 */
public record DrawnSprite(@NotNull Identifier texture, int index) implements UvMapping {
    /**
     * How far the positions of two sprites are apart. Those of one sprite are from 0 to 1.
     */
    static final int SPACING = 4;

    public float getU0() {
        return this.getU(0);
    }

    public float getU1() {
        return this.getU(1);
    }

    @Override
    public float getU(float offset) {
        return this.index * SPACING + offset;
    }

    public float getV0() {
        return 0;
    }

    public float getV1() {
        return 1;
    }

    @Override
    public float getV(float offset) {
        return offset;
    }
}
