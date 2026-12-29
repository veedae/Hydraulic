package org.geysermc.hydraulic.item;

import net.kyori.adventure.key.Key;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import org.geysermc.hydraulic.block.BlockModel;
import org.geysermc.hydraulic.pack.ModAssets;
import org.geysermc.hydraulic.pack.PackLogListener;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.geysermc.hydraulic.util.ImageUtil;
import org.geysermc.pack.bedrock.resource.BedrockResourcePack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.item.ReferenceItemModel;
import team.unnamed.creative.item.tint.ConstantTintSource;
import team.unnamed.creative.item.tint.CustomModelDataTintSource;
import team.unnamed.creative.item.tint.GrassTintSource;
import team.unnamed.creative.item.tint.KeyedAndBackedTintSource;
import team.unnamed.creative.item.tint.TintSource;
import team.unnamed.creative.model.Model;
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
public record ItemIcon(@NotNull List<Layer> layers) {
    /**
     * Works out the icon of an item.
     *
     * @param assets the assets of every mod
     * @param item the item
     * @param logListener reports problems with its models
     * @return the icon, or null if the item isn't drawn from flat textures
     */
    @Nullable
    public static ItemIcon of(@NotNull ModAssets assets, @NotNull Item item, @NotNull PackLogListener logListener) {
        List<Layer> layers = new ArrayList<>();
        for (ReferenceItemModel reference : ItemModels.inInventory(assets, item)) {
            Model model = assets.model(reference.model());
            if (model == null) {
                logListener.warn("Missing model " + reference.model() + " for item " + BuiltInRegistries.ITEM.getKey(item));
                continue;
            }

            BlockModel resolved = BlockModel.of(assets, model, logListener);
            if (!resolved.elements().isEmpty()) {
                return null;
            }
            layers.addAll(layers(assets, resolved, reference.tints()));
        }

        return layers.isEmpty() ? null : new ItemIcon(layers);
    }

    // The layers a model without any elements is drawn with
    @NotNull
    private static List<Layer> layers(@NotNull ModAssets assets, @NotNull BlockModel model, @NotNull List<TintSource> tints) {
        List<Layer> layers = new ArrayList<>();
        for (int i = 0; model.texture("layer" + i) instanceof ModelTexture texture && texture.key() != null; i++) {
            layers.add(new Layer(texture.key(), i < tints.size() ? ItemTints.color(assets, tints.get(i)) : ImageUtil.UNTINTED));
        }
        return layers;
    }

    /**
     * Gets where the texture of this icon is in a pack, and adds it if it isn't in there yet.
     *
     * @param pack the Bedrock pack
     * @param assets the assets of every mod
     * @param mod the mod the pack is for
     * @param item the id of the item, which the texture is named after if it's added
     * @return the path without the extension, or null if none of the textures exist
     */
    @Nullable
    public String addTo(@NotNull BedrockResourcePack pack, @NotNull ModAssets assets, @NotNull ModInfo mod, @NotNull Identifier item) {
        Key texture = this.texture(assets);
        if (texture != null && mod.equals(assets.textureOwner(texture))) {
            return assets.bedrockPath(texture);
        }

        byte[] image = this.bake(assets);
        if (image == null) {
            return null;
        }

        String path = "textures/items/" + mod.namespace() + "/baked/" + item.getPath();
        pack.addExtraFile(image, path + ".png");
        return path;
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
