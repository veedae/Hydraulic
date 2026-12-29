package org.geysermc.hydraulic.renderer.client;

import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Takes the place of the client's {@code RenderType}, as the texture is all that matters of it.
 *
 * @param file the file of the texture, or null if there is none
 */
public record DrawnTexture(@Nullable Identifier file) {
    // The binding of the only texture that isn't for lighting or effects
    private static final String TEXTURE = "Sampler0";

    /**
     * Makes a render type that a mod has its own setup for.
     *
     * @param name the name of the render type
     * @param setup the setup
     * @return the texture of the setup
     */
    @NotNull
    public static DrawnTexture create(@NotNull String name, @NotNull RenderSetup setup) {
        try {
            // The loader of this class makes these public
            Object binding = ((Map<?, ?>) RenderSetup.class.getField("textures").get(setup)).get(TEXTURE);
            return new DrawnTexture(binding == null ? null : (Identifier) binding.getClass().getMethod("location").invoke(binding));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
