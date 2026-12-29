package org.geysermc.hydraulic.block;

import com.mojang.math.OctahedralGroup;
import com.mojang.math.Quadrant;
import net.minecraft.core.Direction;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import team.unnamed.creative.base.Axis3D;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.ElementRotation;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
    void rotatesInTheSameOrderAsTheGame() {
        for (Quadrant x : Quadrant.values()) {
            for (Quadrant y : Quadrant.values()) {
                for (Quadrant z : Quadrant.values()) {
                    OctahedralGroup expected = Quadrant.fromXYZAngles(x, y, z);
                    ModelRotation rotation = new ModelRotation(x.shift * 90, y.shift * 90, z.shift * 90, false);
                    Element rotated = ElementBaker.rotate(List.of(prepare(BOX)), rotation).getFirst();
                    for (CubeFace face : CubeFace.values()) {
                        Direction direction = expected.rotate(Direction.valueOf(face.name()));
                        assertEquals("#" + face.name().toLowerCase(Locale.ROOT), rotated.faces().get(CubeFace.valueOf(direction.name())).texture(), rotation.toString());
                    }
                }
            }
        }
    }

    @Test
    void turnsDiagonally() {
        // The mod stretches every corner on the axis, and turns it afterwards
        Matrix3f expected = new Matrix3f().rotationY((float) Math.toRadians(-45)).scale(1, 1, (float) Math.sqrt(2));
        for (float angle : new float[] { 0, 45, 90 }) {
            ElementRotation rotation = angle == 0 ? null : ElementRotation.of(new Vector3Float(2, 3, 4), Axis3D.Y, angle, false);
            // Something that is already at an angle would be skewed, so only check the center for those
            boolean skewed = angle == 45;
            for (Vector3Float point : skewed ? List.of(new Vector3Float(2, 3, 4)) : List.of(BOX.from(), BOX.to())) {
                Element element = BOX.toBuilder().from(point).to(point).rotation(rotation).build();
                Vector3f turned = expected.transform(position(element).sub(8, 8, 8)).add(8, 8, 8);
                assertTrue(turned.equals(position(ElementBaker.turnDiagonally(element, Axis3D.Z)), 0.001f), angle + " " + point);
            }
        }
    }

    @Test
    void stretchesFlatElementsThatAreAtAnAngle() {
        Matrix3f expected = new Matrix3f().rotationY((float) Math.toRadians(-45)).scale(1, 1, (float) Math.sqrt(2));
        ElementRotation rotation = ElementRotation.of(new Vector3Float(5, 12, 3), Axis3D.Y, -45, false);
        Element flat = BOX.toBuilder().from(new Vector3Float(-1, 0, 1)).to(new Vector3Float(15, 16, 1)).rotation(rotation).build();
        Element turned = ElementBaker.turnDiagonally(flat, Axis3D.Z);
        assertCorner(expected, flat, flat.from(), turned, turned.from());
        assertCorner(expected, flat, flat.to(), turned, turned.to());
    }

    private static void assertCorner(Matrix3f expected, Element original, Vector3Float corner, Element turned, Vector3Float turnedCorner) {
        Vector3f position = position(original.toBuilder().from(corner).to(corner).build());
        Vector3f turnedPosition = position(turned.toBuilder().from(turnedCorner).to(turnedCorner).build());
        assertTrue(expected.transform(position.sub(8, 8, 8)).add(8, 8, 8).equals(turnedPosition, 0.001f), turnedPosition::toString);
    }

    @Test
    void fullTurnChangesNothing() {
        Element rotated = prepare(BOX);
        for (int i = 0; i < 4; i++) {
            rotated = ElementBaker.rotate(List.of(rotated), new ModelRotation(90, 0, 0, false)).getFirst();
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
        return ElementBaker.rotate(ElementBaker.prepare(List.of(element)), new ModelRotation(x, y, 0, uvLock)).getFirst();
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

    // Gets where the start of an element is after its rotation
    private static Vector3f position(Element element) {
        Vector3f position = new Vector3f(element.from().x(), element.from().y(), element.from().z());
        ElementRotation rotation = element.rotation();
        if (rotation == null) {
            return position;
        }

        Vector3f origin = new Vector3f(rotation.origin().x(), rotation.origin().y(), rotation.origin().z());
        Vector3Float angles = rotation.rotation();
        return position.sub(origin)
                .rotateX((float) Math.toRadians(angles.x()))
                .rotateY((float) Math.toRadians(angles.y()))
                .rotateZ((float) Math.toRadians(angles.z()))
                .add(origin);
    }
}
