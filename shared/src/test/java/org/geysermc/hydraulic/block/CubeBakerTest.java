package org.geysermc.hydraulic.block;

import net.minecraft.resources.Identifier;
import org.geysermc.hydraulic.renderer.DrawnCube;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.texture.TextureUV;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CubeBakerTest {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("test", "entity/chest");
    private static final float PRECISION = 0.01f;

    @Test
    void keepsStraightCubes() {
        Element element = CubeBaker.bake(cube(new Matrix4f().translation(0.25f, 0, 0.25f)), "0", 0);
        assertNotNull(element);
        assertNull(element.rotation());
        assertEquals(6, element.faces().size());
        assertSameCorners(new Matrix4f().translation(0.25f, 0, 0.25f));
    }

    @Test
    void turnsQuarters() {
        for (int turns = 0; turns < 4; turns++) {
            Matrix4f pose = new Matrix4f().translation(0.5f, 0.5f, 0.5f).rotateY((float) Math.toRadians(90 * turns));
            Element element = CubeBaker.bake(cube(pose), "0", 0);
            assertNotNull(element);
            assertNull(element.rotation());
            assertSameCorners(pose);
        }
    }

    @Test
    void keepsAnyRotation() {
        assertSameCorners(new Matrix4f().translation(0.5f, 0.2f, 0.5f).rotateY(0.3f));
        assertSameCorners(new Matrix4f().translation(0.5f, 0.2f, 0.5f).rotateXYZ(0.4f, 1.9f, -2.5f));
        assertSameCorners(new Matrix4f().translation(0.5f, 0.2f, 0.5f).rotateXYZ(-3, 0.7f, 1.2f).scale(0.5f, 0.8f, 0.6f));
    }

    @Test
    void keepsFlippedCubes() {
        // Entity models are upside down
        assertSameCorners(new Matrix4f().translation(0.5f, 1, 0.5f).scale(1, -1, -1));
        assertSameCorners(new Matrix4f().translation(0.5f, 1, 0.5f).scale(-1, 1, 1));
        assertSameCorners(new Matrix4f().translation(0.5f, 1, 0.5f).rotateY(0.6f).scale(1, 1, -1));
    }

    @Test
    void keepsSingleFaces() {
        List<DrawnCube.Corner> corners = List.of(corner(0, 0.5f, 0, 0, 0), corner(0, 0.5f, 1, 0, 1), corner(1, 0.5f, 1, 1, 1), corner(1, 0.5f, 0, 1, 0));
        DrawnCube cube = DrawnCube.ofFace(TEXTURE, 0xFFFFFF, corners);
        assertNotNull(cube);
        Element element = CubeBaker.bake(cube, "0", 0);
        assertNotNull(element);
        assertEquals(Map.of(CubeFace.UP, ElementFace.face(TextureUV.uv(0, 0, 1, 1), "#0", null, 0, 0)), element.faces());
        assertEquals(new Vector3Float(0, 8, 0), element.from());
        assertEquals(new Vector3Float(16, 8, 16), element.to());
    }

    @Test
    void ignoresWhatCannotBeSeen() {
        assertNull(CubeBaker.bake(cube(new Matrix4f().scale(1, 0, 1)), "0", 0));
        assertNull(DrawnCube.ofFace(TEXTURE, 0xFFFFFF, List.of(corner(0, 0, 0, 0, 0), corner(0, 0, 0, 0, 1), corner(1, 0, 0, 1, 1), corner(1, 0, 0, 1, 0))));
    }

    /**
     * Checks that every corner is still at the same position, with the same position on the texture.
     */
    private static void assertSameCorners(Matrix4f pose) {
        DrawnCube cube = cube(pose);
        Element element = CubeBaker.bake(cube, "0", 0);
        assertNotNull(element);

        List<DrawnCube.Corner> actual = corners(element);
        for (DrawnCube.Face face : cube.faces()) {
            for (DrawnCube.Corner corner : face.corners()) {
                Vector3f expected = pose.transformPosition(corner.position(), new Vector3f()).mul(16);
                assertTrue(actual.stream().anyMatch(other -> other.position().distance(expected) < PRECISION
                        && Math.abs(other.u() - corner.u()) < PRECISION && Math.abs(other.v() - corner.v()) < PRECISION), () -> "Missing " + corner);
            }
        }
    }

    private static List<DrawnCube.Corner> corners(Element element) {
        Vector3f from = vector(element.from());
        Vector3f to = vector(element.to());
        Vector3f center = from.add(to, new Vector3f()).div(2);
        Vector3f half = to.sub(from, new Vector3f()).div(2);
        Vector3f angles = element.rotation() == null ? new Vector3f() : vector(element.rotation().rotation()).mul((float) Math.toRadians(1));
        Matrix4f rotation = new Matrix4f().rotationZYX(angles.z, angles.y, angles.x);

        List<DrawnCube.Corner> corners = new ArrayList<>();
        element.faces().forEach((direction, face) -> {
            Vector3f normal = vector(ElementBaker.normal(direction));
            Vector3f up = vector(ElementBaker.up(direction));
            Vector3f right = up.cross(normal, new Vector3f());
            float[][] uvs = {{face.uv().from().x(), face.uv().from().y()}, {face.uv().to().x(), face.uv().from().y()},
                    {face.uv().to().x(), face.uv().to().y()}, {face.uv().from().x(), face.uv().to().y()}};
            int[][] sides = {{-1, 1}, {1, 1}, {1, -1}, {-1, -1}};
            for (int i = 0; i < 4; i++) {
                float[] uv = uvs[Math.floorMod(i - face.rotation() / 90, 4)];
                Vector3f position = new Vector3f(normal).fma(sides[i][0], right).fma(sides[i][1], up).mul(half);
                corners.add(new DrawnCube.Corner(rotation.transformPosition(position).add(center), uv[0], uv[1]));
            }
        });
        return corners;
    }

    /**
     * Makes a cube that isn't symmetrical, with other positions on the texture for each corner.
     */
    private static DrawnCube cube(Matrix4f pose) {
        float[] x = {-0.1f, 0.2f};
        float[] y = {0, 0.4f};
        float[] z = {-0.3f, 0.15f};
        int[][][] faces = {
                {{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}}, {{0, 0, 1}, {0, 0, 0}, {1, 0, 0}, {1, 0, 1}},
                {{1, 1, 0}, {1, 0, 0}, {0, 0, 0}, {0, 1, 0}}, {{0, 1, 1}, {0, 0, 1}, {1, 0, 1}, {1, 1, 1}},
                {{0, 1, 0}, {0, 0, 0}, {0, 0, 1}, {0, 1, 1}}, {{1, 1, 1}, {1, 0, 1}, {1, 0, 0}, {1, 1, 0}}
        };
        List<DrawnCube.Face> drawn = new ArrayList<>();
        for (int i = 0; i < faces.length; i++) {
            float u = i * 0.1f;
            float[][] uvs = {{u, 0}, {u, 0.3f}, {u + 0.1f, 0.3f}, {u + 0.1f, 0}};
            List<DrawnCube.Corner> corners = new ArrayList<>();
            for (int j = 0; j < 4; j++) {
                corners.add(corner(x[faces[i][j][0]], y[faces[i][j][1]], z[faces[i][j][2]], uvs[j][0], uvs[j][1]));
            }
            drawn.add(new DrawnCube.Face(corners));
        }
        return new DrawnCube(TEXTURE, 0xFFFFFF, pose, drawn);
    }

    private static DrawnCube.Corner corner(float x, float y, float z, float u, float v) {
        return new DrawnCube.Corner(new Vector3f(x, y, z), u, v);
    }

    private static Vector3f vector(Vector3Float vector) {
        return new Vector3f(vector.x(), vector.y(), vector.z());
    }
}
