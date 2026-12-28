package org.geysermc.hydraulic.util;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
