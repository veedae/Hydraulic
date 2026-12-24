package org.geysermc.hydraulic.item;

import org.geysermc.hydraulic.block.DefaultUvs;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector2Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.model.ModelTexture;
import team.unnamed.creative.texture.TextureUV;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The textures of a model next to each other in one image, as the items and entities of Bedrock only have one.
 *
 * @param model the model, with all of its faces on the image
 * @param image the image
 */
record TextureAtlas(@NotNull Model model, @NotNull BufferedImage image) {
    /**
     * Puts the textures of a model next to each other.
     *
     * @param model the stitched model
     * @param textures gets the image of a texture, or null if there is none
     * @return the atlas, or null if the model has no textures
     */
    @Nullable
    static TextureAtlas of(@NotNull Model model, @NotNull Function<ModelTexture, @Nullable BufferedImage> textures) {
        Model filled = DefaultUvs.fill(model);
        Map<String, BufferedImage> images = new LinkedHashMap<>();
        for (Element element : filled.elements()) {
            for (ElementFace face : element.faces().values()) {
                ModelTexture texture = ItemRenderer.texture(filled, face.texture());
                BufferedImage image = texture == null ? null : textures.apply(texture);
                if (image != null) {
                    images.put(face.texture(), image);
                }
            }
        }
        if (images.isEmpty()) {
            return null;
        }

        int width = images.values().stream().mapToInt(BufferedImage::getWidth).sum();
        int height = images.values().stream().mapToInt(BufferedImage::getHeight).max().orElseThrow();
        BufferedImage atlas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = atlas.createGraphics();
        Map<String, TextureUV> areas = new HashMap<>();
        int x = 0;
        for (Map.Entry<String, BufferedImage> entry : images.entrySet()) {
            BufferedImage image = entry.getValue();
            graphics.drawImage(image, x, 0, null);
            areas.put(entry.getKey(), TextureUV.uv((float) x / width, 0, (float) (x + image.getWidth()) / width, (float) image.getHeight() / height));
            x += image.getWidth();
        }
        graphics.dispose();

        List<Element> elements = filled.elements().stream().map(element -> move(element, areas)).toList();
        return new TextureAtlas(filled.toBuilder().elements(elements).build(), atlas);
    }

    private static Element move(Element element, Map<String, TextureUV> areas) {
        Map<CubeFace, ElementFace> faces = new HashMap<>();
        element.faces().forEach((direction, face) -> {
            TextureUV area = areas.get(face.texture());
            if (area != null) {
                TextureUV uv = TextureUV.uv(move(face.uv().from(), area), move(face.uv().to(), area));
                faces.put(direction, ElementFace.face(uv, face.texture(), face.cullFace(), face.rotation(), face.tintIndex()));
            }
        });
        return element.toBuilder().faces(faces).build();
    }

    private static Vector2Float move(Vector2Float point, TextureUV area) {
        return area.from().add(point.multiply(area.to().subtract(area.from())));
    }
}
