package org.geysermc.hydraulic.block;

import com.mojang.math.OctahedralGroup;
import com.mojang.math.Quadrant;
import net.kyori.adventure.key.Key;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.texture.TextureUV;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RotationBakerTest {
    @Test
    void turnsTheSameWayAsVanilla() {
        // On the top, in the north west
        Element element = Element.element()
                .from(new Vector3Float(0, 15, 0))
                .to(new Vector3Float(2, 16, 3))
                .faces(Map.of(CubeFace.UP, ElementFace.face().texture("#top").uv(TextureUV.uv(0, 0, 1, 1)).build()))
                .build();
        Model model = Model.model().key(Key.key("test:block")).elements(element).build();

        for (Quadrant x : Quadrant.values()) {
            for (Quadrant y : Quadrant.values()) {
                for (Quadrant z : Quadrant.values()) {
                    OctahedralGroup expected = Quadrant.fromXYZAngles(x, y, z);
                    Element turned = RotationBaker.bake(model, x.ordinal() * 90, y.ordinal() * 90, z.ordinal() * 90).getFirst();
                    String turn = x + " " + y + " " + z;

                    assertEquals(CubeFace.valueOf(expected.rotate(Direction.UP).name()), turned.faces().keySet().iterator().next(), turn);
                    assertEquals(side(turned, expected.rotate(Direction.NORTH)), 0, turn);
                    assertEquals(side(turned, expected.rotate(Direction.WEST)), 0, turn);
                }
            }
        }
    }

    /**
     * Gets how far an element is from a side of the block.
     */
    private static float side(Element element, Direction side) {
        boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        Vector3Float corner = positive ? element.to() : element.from();
        float position = (float) side.getAxis().choose(corner.x(), corner.y(), corner.z());
        return positive ? 16 - position : position;
    }
}
