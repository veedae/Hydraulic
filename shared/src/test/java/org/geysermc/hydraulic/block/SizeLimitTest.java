package org.geysermc.hydraulic.block;

import org.junit.jupiter.api.Test;
import team.unnamed.creative.base.Axis3D;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.ElementRotation;
import team.unnamed.creative.texture.TextureUV;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class SizeLimitTest {
    @Test
    void keepsModelsThatFit() {
        List<Element> elements = List.of(element(-7, 0, -7, 23, 30, 23));
        assertSame(elements, SizeLimit.fit(elements));
    }

    @Test
    void onlySqueezesAxesThatAreTooLarge() {
        Element fitted = SizeLimit.fit(List.of(element(-16, 0, 0, 32, 4, 16))).getFirst();
        assertVector(-7, 0, 0, fitted.from());
        assertVector(23, 4, 16, fitted.to());
    }

    @Test
    void keepsTallModelsOnTheGround() {
        Element fitted = SizeLimit.fit(List.of(element(0, 0, 0, 16, 32, 16))).getFirst();
        assertVector(0, 0, 0, fitted.from());
        assertVector(16, 30, 16, fitted.to());
    }

    @Test
    void lowersModelsThatAreTooHigh() {
        Element fitted = SizeLimit.fit(List.of(element(0, 8, 0, 16, 32, 16))).getFirst();
        assertVector(16, 30, 16, fitted.to());
    }

    @Test
    void takesRotationsIntoAccount() {
        Element turned = element(-8, 0, 7, 24, 1, 9).toBuilder()
                .rotation(new ElementRotation(new Vector3Float(8, 8, 8), new Vector3Float(0, 45, 0), false))
                .build();
        List<Element> elements = List.of(turned);
        assertSame(elements, SizeLimit.fit(elements));

        Element upright = turned.toBuilder().rotation(new ElementRotation(new Vector3Float(8, 8, 8), new Vector3Float(0, 90, 0), false)).build();
        List<Vector3Float> corners = ElementBaker.corners(SizeLimit.fit(List.of(upright)).getFirst());
        assertEquals(-7, corners.stream().mapToDouble(corner -> corner.get(Axis3D.Z)).min().orElseThrow(), 0.01);
        assertEquals(23, corners.stream().mapToDouble(corner -> corner.get(Axis3D.Z)).max().orElseThrow(), 0.01);
    }

    @Test
    void makesModelsNextToTheBlockReachIt() {
        List<Element> fitted = SizeLimit.fit(List.of(element(0, 16, 0, 16, 24, 16)));
        assertEquals(2, fitted.size());
        assertNull(fitted.getLast().faces().get(CubeFace.UP).uv());
        assertVector(8, 15, 8, fitted.getLast().from());
    }

    private static Element element(float fromX, float fromY, float fromZ, float toX, float toY, float toZ) {
        return Element.element().from(new Vector3Float(fromX, fromY, fromZ)).to(new Vector3Float(toX, toY, toZ))
                .faces(Map.of(CubeFace.UP, ElementFace.face().texture("#0").uv(TextureUV.uv(0, 0, 1, 1)).build()))
                .build();
    }

    private static void assertVector(float x, float y, float z, Vector3Float actual) {
        assertEquals(x, actual.x(), 0.01);
        assertEquals(y, actual.y(), 0.01);
        assertEquals(z, actual.z(), 0.01);
    }
}
