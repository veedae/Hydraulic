package org.geysermc.hydraulic.item;

import net.kyori.adventure.key.Key;
import org.geysermc.hydraulic.pack.ModAssets;
import org.geysermc.hydraulic.util.ImageUtil;
import org.jetbrains.annotations.NotNull;
import team.unnamed.creative.item.tint.ConstantTintSource;
import team.unnamed.creative.item.tint.CustomModelDataTintSource;
import team.unnamed.creative.item.tint.GrassTintSource;
import team.unnamed.creative.item.tint.KeyedAndBackedTintSource;
import team.unnamed.creative.item.tint.TintSource;
import team.unnamed.creative.texture.Texture;

import java.awt.image.BufferedImage;

/**
 * Works out the colours item models are tinted with.
 */
public final class ItemTints {
    private static final Key GRASS_COLORMAP = Key.key("colormap/grass");

    private ItemTints() {
    }

    /**
     * Gets the colour of a tint for an item that hasn't been dyed or changed in any other way.
     *
     * @param assets the assets of every mod
     * @param tint the tint
     * @return the colour, as {@code 0xRRGGBB}
     */
    public static int color(@NotNull ModAssets assets, @NotNull TintSource tint) {
        int color = switch (tint) {
            case ConstantTintSource constant -> constant.tint();
            case GrassTintSource grass -> grassColor(assets, grass.temperature(), grass.downfall());
            case KeyedAndBackedTintSource backed -> backed.defaultTint();
            case CustomModelDataTintSource customModelData -> customModelData.defaultTint();
            default -> ImageUtil.UNTINTED;
        };
        return color & 0xFFFFFF;
    }

    /**
     * Gets the grass colour for the given climate from the grass colormap, the same way Java does.
     */
    private static int grassColor(ModAssets assets, float temperature, float downfall) {
        Texture texture = assets.texture(GRASS_COLORMAP);
        BufferedImage colormap = texture == null ? null : ImageUtil.read(texture.data());
        if (colormap == null) {
            return ImageUtil.UNTINTED;
        }

        temperature = Math.clamp(temperature, 0, 1);
        downfall = Math.clamp(downfall, 0, 1) * temperature;
        return colormap.getRGB((int) ((1 - temperature) * 255), (int) ((1 - downfall) * 255));
    }
}
