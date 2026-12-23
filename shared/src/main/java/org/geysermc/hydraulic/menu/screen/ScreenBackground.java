package org.geysermc.hydraulic.menu.screen;

import net.kyori.adventure.key.Key;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Function;

/**
 * What a Java screen draws behind its slots.
 *
 * @param width the width of the screen
 * @param height the height of the screen
 * @param images the images it draws, from back to front
 */
public record ScreenBackground(int width, int height, @NotNull List<Image> images) {
    /**
     * An image drawn on the screen.
     *
     * @param texture the texture to draw a part of
     * @param x the horizontal position on the screen
     * @param y the vertical position on the screen
     * @param width the width on the screen
     * @param height the height on the screen
     * @param u the horizontal position in the texture
     * @param v the vertical position in the texture
     * @param regionWidth the width in the texture
     * @param regionHeight the height in the texture
     * @param textureWidth the width the texture is expected to have
     * @param textureHeight the height the texture is expected to have
     */
    public record Image(@NotNull Key texture, int x, int y, int width, int height, int u, int v,
                        int regionWidth, int regionHeight, int textureWidth, int textureHeight) {
    }

    /**
     * Gets the area that is drawn on, relative to the screen. Some screens have parts that stick out, such as tabs.
     *
     * @return the area, which is at least as big as the screen
     */
    @NotNull
    public Rectangle area() {
        return this.images.stream()
                .map(image -> new Rectangle(image.x(), image.y(), image.width(), image.height()))
                .reduce(new Rectangle(this.width, this.height), Rectangle::union);
    }

    /**
     * Draws the background the way the Java screen does.
     *
     * @param textures gets the image of a texture, or {@code null} if there is none
     * @return an image of the {@link #area() area}, or {@code null} if none of the textures were found
     */
    @Nullable
    public BufferedImage draw(@NotNull Function<Key, BufferedImage> textures) {
        Rectangle area = this.area();
        BufferedImage background = null;
        Graphics2D graphics = null;
        for (Image image : this.images) {
            BufferedImage texture = textures.apply(image.texture());
            if (texture == null) {
                continue;
            }

            if (background == null) {
                // Keep the detail of textures with a higher resolution
                int scale = Math.max(1, texture.getWidth() / image.textureWidth());
                background = new BufferedImage(area.width * scale, area.height * scale, BufferedImage.TYPE_INT_ARGB);
                graphics = background.createGraphics();
                graphics.scale(scale, scale);
                graphics.translate(-area.x, -area.y);
            }

            float scaleX = texture.getWidth() / (float) image.textureWidth();
            float scaleY = texture.getHeight() / (float) image.textureHeight();
            graphics.drawImage(texture,
                    image.x(), image.y(), image.x() + image.width(), image.y() + image.height(),
                    Math.round(image.u() * scaleX), Math.round(image.v() * scaleY),
                    Math.round((image.u() + image.regionWidth()) * scaleX), Math.round((image.v() + image.regionHeight()) * scaleY),
                    null);
        }

        if (graphics != null) {
            graphics.dispose();
        }
        return background;
    }
}
