package org.geysermc.hydraulic.item;

import net.kyori.adventure.key.Key;
import org.geysermc.hydraulic.block.BlockModel;
import org.geysermc.hydraulic.pack.ModAssets;
import org.geysermc.hydraulic.util.ImageUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.item.tint.ConstantTintSource;
import team.unnamed.creative.item.tint.CustomModelDataTintSource;
import team.unnamed.creative.item.tint.GrassTintSource;
import team.unnamed.creative.item.tint.KeyedAndBackedTintSource;
import team.unnamed.creative.item.tint.TintSource;
import team.unnamed.creative.model.ModelTexture;
import team.unnamed.creative.texture.Texture;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * The icon of an item that is drawn from flat textures.
 *
 * @param layers the textures, bottom first
 */
record ItemIcon(@NotNull List<Layer> layers) {
    /**
     * Gets the layers a model without any elements is drawn with.
     *
     * @param assets the assets of every mod
     * @param model the model
     * @param tints the tint of each layer
     * @return the layers, bottom first
     */
    @NotNull
    static List<Layer> layers(@NotNull ModAssets assets, @NotNull BlockModel model, @NotNull List<TintSource> tints) {
        List<Layer> layers = new ArrayList<>();
        for (int i = 0; model.texture("layer" + i) instanceof ModelTexture texture && texture.key() != null; i++) {
            layers.add(new Layer(texture.key(), i < tints.size() ? ItemTints.color(assets, tints.get(i)) : ImageUtil.UNTINTED));
        }
        return layers;
    }

    /**
     * Gets the texture that already looks the same as this icon, if there is one.
     *
     * @param assets the assets of every mod
     * @return the key of the texture, or null if the icon has to be baked
     */
    @Nullable
    Key texture(@NotNull ModAssets assets) {
        Layer layer = this.layers.getFirst();
        Texture texture = assets.texture(layer.texture());
        // Bedrock can't animate icons
        boolean usable = this.layers.size() == 1 && layer.tint() == ImageUtil.UNTINTED && texture != null && ImageUtil.animation(texture) == null;
        return usable ? layer.texture() : null;
    }

    /**
     * Bakes the layers and their tints into one image, as Bedrock icons can't be tinted.
     *
     * @param assets the assets of every mod
     * @return the icon as a PNG, or null if none of its textures exist
     */
    byte @Nullable [] bake(@NotNull ModAssets assets) {
        List<BufferedImage> images = new ArrayList<>();
        List<Integer> tints = new ArrayList<>();
        for (Layer layer : this.layers) {
            Texture texture = assets.texture(layer.texture());
            BufferedImage image = texture == null ? null : ImageUtil.readFirstFrame(texture);
            if (image != null) {
                images.add(image);
                tints.add(layer.tint());
            }
        }

        return images.isEmpty() ? null : ImageUtil.toPng(ImageUtil.combine(images, tints));
    }

    /**
     * A layer of an icon.
     *
     * @param texture the key of the texture, as used in models
     * @param tint the colour the texture is multiplied by, as {@code 0xRRGGBB}
     */
    record Layer(@NotNull Key texture, int tint) {
    }
}
