package org.geysermc.hydraulic.item;

import net.kyori.adventure.key.Key;
import org.junit.jupiter.api.Test;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.model.ModelTexture;
import team.unnamed.creative.model.ModelTextures;
import team.unnamed.creative.texture.TextureUV;

import java.awt.image.BufferedImage;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ItemRendererTest {
    private static final int RED = 0xFFFF0000;
    private static final int BLUE = 0xFF0000FF;

    @Test
    void frontOfTheModelIsShown() {
        BufferedImage icon = render(CubeFace.SOUTH, 0);

        assertEquals(0, icon.getRGB(2, 32));
        assertEquals(RED, icon.getRGB(18, 32));
        assertEquals(BLUE, icon.getRGB(45, 32));
        assertEquals(0, icon.getRGB(60, 32));
    }

    @Test
    void texturesCanBeTurned() {
        BufferedImage icon = render(CubeFace.SOUTH, 90);

        assertEquals(RED, icon.getRGB(32, 2));
        assertEquals(BLUE, icon.getRGB(32, 60));
    }

    @Test
    void backOfTheModelIsHidden() {
        assertEquals(0, render(CubeFace.NORTH, 0).getRGB(32, 32));
    }

    // Half a block wide, with a texture that is red on the left and blue on the right
    private static BufferedImage render(CubeFace face, int rotation) {
        BufferedImage texture = new BufferedImage(2, 1, BufferedImage.TYPE_INT_ARGB);
        texture.setRGB(0, 0, RED);
        texture.setRGB(1, 0, BLUE);

        Element element = Element.element()
                .from(new Vector3Float(4, 0, 0))
                .to(new Vector3Float(12, 16, 16))
                .faces(Map.of(face, ElementFace.face(TextureUV.uv(0, 0, 1, 1), "#side", null, rotation, -1)))
                .build();
        Model model = Model.model()
                .key(Key.key("example:item/slab"))
                .textures(ModelTextures.builder().variables(Map.of("side", ModelTexture.ofKey(Key.key("example:side")))).build())
                .elements(element)
                .guiLight(Model.GuiLight.FRONT)
                .build();
        return ItemRenderer.render(model, _ -> texture);
    }
}
