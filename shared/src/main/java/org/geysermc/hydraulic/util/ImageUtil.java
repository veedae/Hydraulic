package org.geysermc.hydraulic.util;

import net.minecraft.util.ARGB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.base.Writable;

import javax.imageio.ImageIO;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.awt.image.Raster;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/**
 * Utility class for images.
 */
public class ImageUtil {
    /**
     * Reads an image from the given data.
     *
     * @param data the image data, EG a texture
     * @return the image, or null if it couldn't be read
     */
    @Nullable
    public static BufferedImage read(@NotNull Writable data) {
        try {
            return read(data.toByteArray());
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * Reads an image from the given data.
     *
     * @param data the image data, EG a texture
     * @return the image, or null if it is in an unknown format
     * @throws IOException if the image couldn't be read
     */
    @Nullable
    public static BufferedImage read(byte @NotNull [] data) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(data));
        return image == null ? null : expandGrayscale(image);
    }

    /**
     * Gives greyscale images a colour for each pixel, keeping the values as they were stored.
     * <p>
     * Java2D sees greyscale images as having linear brightness, so it would draw them brighter than Minecraft does.
     *
     * @param image the image
     * @return the image with colours, or the same image if it already had them
     */
    @NotNull
    public static BufferedImage expandGrayscale(@NotNull BufferedImage image) {
        ColorModel colors = image.getColorModel();
        if (colors.getColorSpace().getType() != ColorSpace.TYPE_GRAY) {
            return image;
        }

        BufferedImage expanded = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Raster raster = image.getRaster();
        int unusedBits = colors.getComponentSize(0) - 8;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int gray = raster.getSample(x, y, 0) >> unusedBits;
                expanded.setRGB(x, y, ARGB.color(image.getRGB(x, y) >>> 24, gray, gray, gray));
            }
        }
        return expanded;
    }

    /**
     * Works out how the given image uses transparency.
     * <p>
     * An image only counts as translucent if at least a quarter of its visible pixels
     * are semi-transparent, so a few anti-aliased edges don't make a cutout texture translucent.
     *
     * @param data the image data, EG a texture
     * @return the transparency of the image
     */
    @NotNull
    public static Transparency transparency(@NotNull Writable data) {
        BufferedImage image = read(data);
        if (image == null || !image.getColorModel().hasAlpha()) {
            return Transparency.OPAQUE;
        }

        int visible = 0;
        int semiTransparent = 0;
        boolean transparent = false;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int alpha = image.getRGB(x, y) >>> 24;
                if (alpha == 0) {
                    transparent = true;
                    continue;
                }

                visible++;
                if (alpha < 255) {
                    semiTransparent++;
                }
            }
        }

        if (semiTransparent > 0 && semiTransparent * 4 >= visible) {
            return Transparency.TRANSLUCENT;
        }

        return transparent || semiTransparent > 0 ? Transparency.CUTOUT : Transparency.OPAQUE;
    }

    public enum Transparency {
        /**
         * Every pixel is fully opaque.
         */
        OPAQUE,
        /**
         * Pixels are either fully opaque or fully transparent, EG leaves or plants.
         */
        CUTOUT,
        /**
         * Pixels are semi-transparent, EG stained glass or ice.
         */
        TRANSLUCENT
    }
}
