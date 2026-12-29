package org.geysermc.hydraulic.renderer;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Draws blocks with the renderers of vanilla and mods. What does so lives in a {@link RendererClassLoader}, so the
 * objects of the client are only known as such in there.
 */
public interface BlockDrawer {
    /**
     * Adds a model that renderers can use.
     *
     * @param model the name of the model
     * @param layer the layer of the model
     * @param definition the {@code LayerDefinition}
     */
    void addLayer(@NotNull Identifier model, @NotNull String layer, @NotNull Object definition);

    /**
     * Adds a renderer.
     *
     * @param type the type of block entity it is for
     * @param provider the {@code BlockEntityRendererProvider}
     */
    void addRenderer(@NotNull BlockEntityType<?> type, @NotNull Object provider);

    /**
     * Adds what a type of skull looks like, which has to happen after the models were added.
     *
     * @param type the type of the skull
     * @param texture the location of the texture
     * @param model the {@code ModelLayerLocation} of the model, or a function that makes it
     */
    void addSkull(SkullBlock.@NotNull Type type, @NotNull Identifier texture, @NotNull Object model);

    /**
     * Checks whether there is a renderer for a type of block entity.
     *
     * @param type the type
     * @return whether there is
     */
    boolean hasRenderer(@NotNull BlockEntityType<?> type);

    /**
     * Gets what a fluid is shown with.
     *
     * @param model the {@code FluidModel.Unbaked}
     * @return the textures
     */
    @NotNull
    FluidTextures fluid(@NotNull Object model);

    /**
     * Draws a block.
     *
     * @param entity the block entity, which is in a level
     * @return the cubes that were drawn
     */
    @NotNull
    List<DrawnCube> draw(@NotNull BlockEntity entity);
}
