package org.geysermc.hydraulic.util;

import net.minecraft.util.ARGB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.base.Writable;
import team.unnamed.creative.metadata.animation.AnimationMeta;
import team.unnamed.creative.texture.Texture;

import javax.imageio.ImageIO;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.awt.image.Raster;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * Utility class for images.
 */
public class ImageUtil {
    /**
     * The colour to multiply images by to keep them as they are.
     */
    public static final int UNTINTED = 0xFFFFFF;

    // Vanilla has tinted textures that are almost, but not exactly, grey
    private static final int MAX_GRAY_DIFFERENCE = 5;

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
     * Reads the first frame of a texture, which is the whole image if it isn't animated.
     *
     * @param texture the texture
     * @return the frame, or null if the image couldn't be read
     */
    @Nullable
    public static BufferedImage readFirstFrame(@NotNull Texture texture) {
        BufferedImage image = read(texture.data());
        AnimationMeta animation = animation(texture);
        if (image == null || animation == null) {
            return image;
        }

        // Frames are square unless the animation has a size
        boolean square = animation.width() == AnimationMeta.DEFAULT_WIDTH && animation.height() == AnimationMeta.DEFAULT_HEIGHT;
        int size = Math.min(image.getWidth(), image.getHeight());
        int width = square ? size : frameSize(animation.width(), image.getWidth());
        int height = square ? size : frameSize(animation.height(), image.getHeight());

        int columns = image.getWidth() / width;
        int rows = image.getHeight() / height;
        int index = animation.frames().isEmpty() ? 0 : animation.frames().getFirst().index() % (columns * rows);
        return image.getSubimage(index % columns * width, index / columns * height, width, height);
    }

    private static int frameSize(int size, int imageSize) {
        return size < 1 || size > imageSize ? imageSize : size;
    }

    /**
     * Gets how a texture is animated.
     *
     * @param texture the texture
     * @return the animation, or null if the texture isn't animated
     */
    @Nullable
    public static AnimationMeta animation(@NotNull Texture texture) {
        return texture.hasMetadata() ? texture.meta().meta(AnimationMeta.class) : null;
    }

    /**
     * Combines layers and their tints into one image, as Bedrock can only draw a single layer without a tint in
     * most places. Layers with different resolutions are scaled up to the largest one.
     *
     * @param layers the image of each layer, bottom first
     * @param tints the colour each layer is multiplied by, as {@code 0xRRGGBB}
     * @return the image
     */
    @NotNull
    public static BufferedImage combine(@NotNull List<BufferedImage> layers, @NotNull List<Integer> tints) {
        int width = layers.stream().mapToInt(BufferedImage::getWidth).max().orElseThrow();
        int height = layers.stream().mapToInt(BufferedImage::getHeight).max().orElseThrow();
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < layers.size(); i++) {
            draw(image, layers.get(i), tints.get(i));
        }
        return image;
    }

    // Multiplies the layer by the tint and composites it over what's below (straight alpha, as PNGs store it), as Java renders item layers.
    private static void draw(@NotNull BufferedImage image, @NotNull BufferedImage layer, int tint) {
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                int source = layer.getRGB(x * layer.getWidth() / image.getWidth(), y * layer.getHeight() / image.getHeight());
                int alpha = source >>> 24;
                if (alpha == 0) {
                    continue;
                }

                int red = ((source >> 16) & 0xFF) * ((tint >> 16) & 0xFF) / 255;
                int green = ((source >> 8) & 0xFF) * ((tint >> 8) & 0xFF) / 255;
                int blue = (source & 0xFF) * (tint & 0xFF) / 255;

                int below = image.getRGB(x, y);
                float a = alpha / 255f;
                // How much of the pixel below still shows through
                float b = (below >>> 24) / 255f * (1 - a);
                float outA = a + b;
                int outRed = Math.round((red * a + ((below >> 16) & 0xFF) * b) / outA);
                int outGreen = Math.round((green * a + ((below >> 8) & 0xFF) * b) / outA);
                int outBlue = Math.round((blue * a + (below & 0xFF) * b) / outA);
                image.setRGB(x, y, (Math.round(outA * 255) << 24) | (outRed << 16) | (outGreen << 8) | outBlue);
            }
        }
    }

    /**
     * Checks if an image mostly has shades of grey, which is what textures need to be tinted.
     *
     * @param image the image
     * @return whether at least half of the visible pixels are grey
     */
    public static boolean isGrayscale(@NotNull BufferedImage image) {
        int visible = 0;
        int gray = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int pixel = image.getRGB(x, y);
                if (ARGB.alpha(pixel) == 0) {
                    continue;
                }

                visible++;
                int brightest = Math.max(ARGB.red(pixel), Math.max(ARGB.green(pixel), ARGB.blue(pixel)));
                int darkest = Math.min(ARGB.red(pixel), Math.min(ARGB.green(pixel), ARGB.blue(pixel)));
                if (brightest - darkest <= MAX_GRAY_DIFFERENCE) {
                    gray++;
                }
            }
        }

        return gray * 2 >= visible;
    }

    /**
     * Writes an image as a PNG.
     *
     * @param image the image
     * @return the PNG
     */
    public static byte @NotNull [] toPng(@NotNull BufferedImage image) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", out);
        } catch (IOException e) {
            throw new UncheckedIOException(e); // Can't happen as this only writes to memory
        }
        return out.toByteArray();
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
