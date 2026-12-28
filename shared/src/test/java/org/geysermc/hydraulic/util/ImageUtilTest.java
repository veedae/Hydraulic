package org.geysermc.hydraulic.util;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ImageUtilTest {
    @Test
    void keepsTheBrightnessOfGrayscaleImages() throws IOException {
        assertEquals(0xFF636363, read(grayscale(BufferedImage.TYPE_BYTE_GRAY, 0x63)).getRGB(0, 0));
        assertEquals(0xFF636363, read(grayscale(BufferedImage.TYPE_USHORT_GRAY, 0x6363)).getRGB(0, 0));
    }

    @Test
    void keepsColoursAsTheyAre() throws IOException {
        BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 0x80123456);
        assertEquals(0x80123456, read(image).getRGB(0, 0));
    }

    @Test
    void semiTransparentBottomLayerKeepsItsColour() {
        assertEquals(0x80FFFFFF, combine(List.of(0x80FFFFFF), ImageUtil.UNTINTED));
    }

    @Test
    void layerOverOpaqueLayerBlends() {
        assertEquals(0xFF808080, combine(List.of(0xFF000000, 0x80FFFFFF), ImageUtil.UNTINTED));
    }

    @Test
    void halfOverHalfAddsUpAlpha() {
        // ~50% white over ~50% black: alpha ~0.75, colour 2/3 white
        assertEquals(0xC0AAAAAA, combine(List.of(0x80000000, 0x80FFFFFF), ImageUtil.UNTINTED));
    }

    @Test
    void tintMultipliesTheLayer() {
        assertEquals(0xFF79C05A, combine(List.of(0xFFFFFFFF), 0x79C05A));
    }

    @Test
    void layersAreScaledToTheLargestOne() {
        BufferedImage small = image(1, 0xFF000000);
        BufferedImage large = image(2, 0);
        large.setRGB(1, 1, 0xFFFFFFFF);

        BufferedImage icon = ImageUtil.combine(List.of(small, large), List.of(ImageUtil.UNTINTED, ImageUtil.UNTINTED));
        assertEquals(2, icon.getWidth());
        assertEquals(0xFF000000, icon.getRGB(1, 0));
        assertEquals(0xFFFFFFFF, icon.getRGB(1, 1));
    }

    @Test
    void textureColoursDecideIfItIsGrayscale() {
        assertTrue(ImageUtil.isGrayscale(image(1, 0xFF808380)));
        assertFalse(ImageUtil.isGrayscale(image(1, 0xFF80A080)));
    }

    // Combines 1x1 layers of the given ARGB colours and returns the resulting pixel
    private static int combine(List<Integer> pixels, int tint) {
        List<BufferedImage> layers = pixels.stream().map(pixel -> image(1, pixel)).toList();
        return ImageUtil.combine(layers, Collections.nCopies(layers.size(), tint)).getRGB(0, 0);
    }

    private static BufferedImage image(int size, int argb) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < size; x++) {
            for (int y = 0; y < size; y++) {
                image.setRGB(x, y, argb);
            }
        }
        return image;
    }

    private static BufferedImage grayscale(int type, int value) {
        BufferedImage image = new BufferedImage(1, 1, type);
        image.getRaster().setSample(0, 0, 0, value);
        return image;
    }

    private static BufferedImage read(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return ImageUtil.read(out.toByteArray());
    }
}
