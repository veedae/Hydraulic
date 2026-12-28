package org.geysermc.hydraulic.block;

import org.junit.jupiter.api.Test;
import team.unnamed.creative.base.Axis3D;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.ElementRotation;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ElementBakerTest {
    // Not symmetrical on any axis
    private static final Element BOX = box(new Vector3Float(1, 2, 3), new Vector3Float(7, 10, 15));

    @Test
    void fillsInUvs() {
        Element prepared = prepare(BOX);
        for (CubeFace face : CubeFace.values()) {
            assertEquals(DefaultUvs.defaultUv(face, BOX.from(), BOX.to()), prepared.faces().get(face).uv());
        }
    }

    @Test
    void rotatesOnY() {
        Element rotated = rotate(BOX, 0, 90, false);
        assertEquals(new Vector3Float(1, 2, 1), rotated.from());
        assertEquals(new Vector3Float(13, 10, 7), rotated.to());

        // Sides move along, while the top and bottom turn in place
        assertEquals("#north", rotated.faces().get(CubeFace.EAST).texture());
        assertEquals("#west", rotated.faces().get(CubeFace.NORTH).texture());
        assertEquals(0, rotated.faces().get(CubeFace.EAST).rotation());
        assertEquals(90, rotated.faces().get(CubeFace.UP).rotation());
        assertEquals(270, rotated.faces().get(CubeFace.DOWN).rotation());
        assertEquals(CubeFace.EAST, rotated.faces().get(CubeFace.EAST).cullFace());
    }

    @Test
    void rotatesOnX() {
        Element rotated = rotate(BOX, 90, 0, false);
        assertEquals(new Vector3Float(1, 3, 6), rotated.from());
        assertEquals(new Vector3Float(7, 15, 14), rotated.to());
        assertEquals("#up", rotated.faces().get(CubeFace.NORTH).texture());
        assertEquals("#south", rotated.faces().get(CubeFace.UP).texture());
    }

    @Test
    void fullTurnChangesNothing() {
        Element rotated = prepare(BOX);
        for (int i = 0; i < 4; i++) {
            rotated = ElementBaker.rotate(List.of(rotated), 90, 0, false).getFirst();
        }

        assertEquals(prepare(BOX), rotated);
    }

    @Test
    void uvLockKeepsTexturesInPlace() {
        for (int x = 0; x < 360; x += 90) {
            for (int y = 0; y < 360; y += 90) {
                Element rotated = rotate(BOX, x, y, true);
                for (Map.Entry<CubeFace, ElementFace> face : rotated.faces().entrySet()) {
                    assertEquals(DefaultUvs.defaultUv(face.getKey(), rotated.from(), rotated.to()), face.getValue().uv());
                    assertEquals(0, face.getValue().rotation());
                }
            }
        }
    }

    @Test
    void rotatesTheAxisOfElementRotations() {
        Element element = BOX.toBuilder().rotation(ElementRotation.of(new Vector3Float(8, 0, 4), Axis3D.X, 22.5f, false)).build();
        ElementRotation rotated = rotate(element, 0, 90, false).rotation();
        assertEquals(new Vector3Float(12, 0, 8), rotated.origin());
        assertEquals(Axis3D.Z, rotated.axis());
        assertEquals(22.5f, rotated.angle());
    }

    @Test
    void appliesRescale() {
        Element plane = box(new Vector3Float(0, 0, 8), new Vector3Float(16, 16, 8)).toBuilder()
                .rotation(ElementRotation.of(new Vector3Float(8, 8, 8), Axis3D.Y, 45, true))
                .build();
        Element prepared = prepare(plane);

        // Reaches the corners of the block when rotated by 45 degrees
        float half = (float) (8 * Math.sqrt(2));
        assertEquals(8 - half, prepared.from().x(), 0.001f);
        assertEquals(8 + half, prepared.to().x(), 0.001f);
        assertEquals(0, prepared.from().y());
        assertEquals(8, prepared.from().z());
    }

    @Test
    void splitsInsideOutElements() {
        Element inverted = box(new Vector3Float(16, 16, 16), Vector3Float.ZERO).toBuilder()
                .faces(Map.of(CubeFace.NORTH, face(CubeFace.NORTH)))
                .build();
        Element prepared = prepare(inverted);

        // Still faces the same way, but is drawn upside down on the far side
        assertEquals(Set.of(CubeFace.NORTH), prepared.faces().keySet());
        assertEquals(new Vector3Float(0, 0, 16), prepared.from());
        assertEquals(new Vector3Float(16, 16, 16), prepared.to());
        assertEquals(180, prepared.faces().get(CubeFace.NORTH).rotation());
    }

    private static Element prepare(Element element) {
        return ElementBaker.prepare(List.of(element)).getFirst();
    }

    private static Element rotate(Element element, int x, int y, boolean uvLock) {
        return ElementBaker.rotate(ElementBaker.prepare(List.of(element)), x, y, uvLock).getFirst();
    }

    private static Element box(Vector3Float from, Vector3Float to) {
        Map<CubeFace, ElementFace> faces = new EnumMap<>(CubeFace.class);
        for (CubeFace face : CubeFace.values()) {
            faces.put(face, face(face));
        }

        return Element.element().from(from).to(to).faces(faces).build();
    }

    // Uses the name of the face as texture, so it can be recognised after being rotated
    private static ElementFace face(CubeFace face) {
        return ElementFace.face(null, "#" + face.name().toLowerCase(), face, 0, ElementFace.DEFAULT_TINT_INDEX);
    }
}
