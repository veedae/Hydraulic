package org.geysermc.hydraulic.block.obj;

import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.texture.TextureUV;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ObjModelsTest {
    @TempDir
    Path folder;

    @Test
    void readsFacesWithTheirMaterials() throws IOException {
        Files.writeString(this.folder.resolve("wheel.mtl"), """
                newmtl Wood
                map_Kd #wood
                newmtl Unused
                """);
        Files.writeString(this.folder.resolve("wheel.obj"), """
                mtllib wheel.mtl
                v 0 0 0
                v 1 0 0
                v 1 1 0
                vt 0.25 0.25
                usemtl Wood
                f 1/1/1 2/1/1 3/1/1
                f -3/-1 -2/-1 -1/-1
                usemtl Unused
                f 1/1/1 2/1/1 3/1/1
                """);

        List<ObjFile.Face> faces = ObjFile.read(this.folder.resolve("wheel.obj"), true).faces();
        assertEquals(2, faces.size());
        assertEquals(faces.get(0), faces.get(1));
        assertEquals("#wood", faces.getFirst().texture());
        assertEquals(new ObjFile.Corner(new Vector3f(1, 0, 0), 0.25f, 0.75f), faces.getFirst().corners().get(1));
    }

    @Test
    void makesOneElementOfARectangle() {
        List<Element> elements = FaceSlicer.slice(List.of(
                corner(0, 0.5f, 0, 0, 0), corner(0, 0.5f, 1, 0, 1), corner(0.5f, 0.5f, 1, 0.5f, 1), corner(0.5f, 0.5f, 0, 0.5f, 0)
        ), "#0");

        assertEquals(1, elements.size());
        Element element = elements.getFirst();
        assertEquals(new Vector3Float(0, 8, 0), element.from());
        assertEquals(new Vector3Float(8, 8, 16), element.to());
        assertEquals(Vector3Float.ZERO, element.rotation().rotation());
        assertEquals(TextureUV.uv(0, 0, 0.5f, 1), element.faces().get(CubeFace.UP).uv());
    }

    @ParameterizedTest
    @CsvSource({ "0, 0, 0", "90, 0, 0", "0, 90, 90", "180, 0, 0", "20, 30, 40", "50, 50, 0" })
    void keepsWhereCornersAre(float x, float y, float z) {
        Matrix3f rotation = new Matrix3f().rotationXYZ((float) Math.toRadians(x), (float) Math.toRadians(y), (float) Math.toRadians(z));
        List<ObjFile.Corner> corners = List.of(
                rotated(rotation, 0, 0, 0, 0), rotated(rotation, 0, 1, 0, 1), rotated(rotation, 0.5f, 1, 0.5f, 1), rotated(rotation, 0.5f, 0, 0.5f, 0)
        );

        Element element = FaceSlicer.slice(corners, "#0").getFirst();
        for (ObjFile.Corner corner : corners) {
            assertTrue(corners(element).stream().anyMatch(position -> position.equals(corner.position(), 0.001f)), () -> "No corner at " + corner.position());
        }
    }

    @Test
    void slicesOtherShapes() {
        List<Element> elements = FaceSlicer.slice(List.of(corner(0, 0, 0, 0, 0), corner(0, 0, 1, 0, 1), corner(1, 0, 1, 1, 1)), "#0");
        assertEquals(16, elements.size());
        assertEquals(16 * 16 / 2f, elements.stream().mapToDouble(ObjModelsTest::area).sum(), 0.01);
    }

    @Test
    void leavesOutFacesWithoutSurface() {
        assertTrue(FaceSlicer.slice(List.of(corner(0, 0, 0, 0, 0), corner(0, 0, 1, 0, 1), corner(0, 0, 1, 1, 1)), "#0").isEmpty());
    }

    private static List<Vector3f> corners(Element element) {
        Vector3Float angles = element.rotation().rotation();
        Vector3Float origin = element.rotation().origin();
        List<Vector3f> corners = new ArrayList<>();
        for (Vector3Float x : List.of(element.from(), element.to())) {
            for (Vector3Float y : List.of(element.from(), element.to())) {
                for (Vector3Float z : List.of(element.from(), element.to())) {
                    corners.add(new Vector3f(x.x() - origin.x(), y.y() - origin.y(), z.z() - origin.z())
                            .rotateX((float) Math.toRadians(angles.x()))
                            .rotateY((float) Math.toRadians(angles.y()))
                            .rotateZ((float) Math.toRadians(angles.z()))
                            .add(origin.x(), origin.y(), origin.z())
                            .div(16));
                }
            }
        }
        return corners;
    }

    private static double area(Element element) {
        return (element.to().x() - element.from().x()) * (element.to().z() - element.from().z());
    }

    private static ObjFile.Corner rotated(Matrix3f rotation, float x, float z, float u, float v) {
        return new ObjFile.Corner(rotation.transform(new Vector3f(x, 0, z)), u, v);
    }

    private static ObjFile.Corner corner(float x, float y, float z, float u, float v) {
        return new ObjFile.Corner(new Vector3f(x, y, z), u, v);
    }
}
