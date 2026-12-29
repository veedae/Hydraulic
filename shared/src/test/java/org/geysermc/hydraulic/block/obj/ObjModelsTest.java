package org.geysermc.hydraulic.block.obj;

import net.kyori.adventure.key.Key;
import org.geysermc.hydraulic.renderer.DrawnCube;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.texture.TextureUV;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ObjModelsTest {
    private static final Map<String, ObjFile.Material> MATERIALS = ObjFile.readMaterials(List.of(
            "newmtl front", "map_Kd #front", "forge_TintIndex 1",
            "newmtl side", "map_Kd create:block/axis",
            "newmtl none"
    ));

    private static final List<String> SQUARE = List.of(
            "mtllib test.mtl",
            "v 0 0 0.5", "v 1 0 0.5", "v 1 0.5 0.5", "v 0 0.5 0.5",
            "vt 0 0", "vt 1 0", "vt 1 0.5", "vt 0 0.5"
    );

    @Test
    void turnsRectanglesIntoElements() {
        Model model = read("usemtl front", "f 1/1 2/2 3/3 4/4");
        Element element = model.elements().getFirst();
        ElementFace face = element.faces().get(CubeFace.SOUTH);
        assertEquals(1, model.elements().size());
        assertVector(0, 0, 8, element.from());
        assertVector(16, 8, 8, element.to());
        assertEquals("#front", face.texture());
        assertEquals(1, face.tintIndex());
        assertEquals(TextureUV.uv(0, 0.5f, 1, 1), face.uv());
    }

    @Test
    void countsFromTheEndForNegativeIndices() {
        assertEquals(read("usemtl front", "f 1/1 2/2 3/3 4/4").elements(), read("usemtl front", "f -4/-4 -3/-3 -2/-2 -1/-1").elements());
    }

    @Test
    void addsTexturesThatAreNotSlots() {
        Model model = read("usemtl side", "f 1/1 2/2 3/3 4/4");
        assertEquals("#create_block_axis", model.elements().getFirst().faces().get(CubeFace.SOUTH).texture());
        assertEquals(Key.key("create:block/axis"), model.textures().variables().get("create_block_axis").key());
    }

    @Test
    void leavesOutFacesWithoutTexture() {
        assertTrue(read("usemtl none", "f 1/1 2/2 3/3 4/4").elements().isEmpty());
    }

    @Test
    void mergesTriangles() {
        Model model = read("usemtl front", "f 1/1 2/2 3/3", "f 3/3 4/4 1/1");
        assertEquals(read("usemtl front", "f 1/1 2/2 3/3 4/4").elements().size(), model.elements().size());
        assertVector(16, 8, 8, model.elements().getFirst().to());
    }

    @Test
    void slicesOtherShapesWithTheSameArea() {
        // Gets narrower from 16 to 8 pixels, over 4 pixels
        List<List<DrawnCube.Corner>> slices = FaceSlicer.slice(List.of(
                corner(0, 0, 0, 0), corner(1, 0, 1, 0), corner(0.75f, 0.25f, 0.75f, 0.25f), corner(0.25f, 0.25f, 0.25f, 0.25f)
        ));
        assertEquals(4, slices.size());

        float area = 0;
        for (List<DrawnCube.Corner> slice : slices) {
            float width = slice.get(1).position().distance(slice.get(0).position());
            area += width * slice.get(2).position().distance(slice.get(1).position());
            assertEquals(width, slice.get(1).u() - slice.get(0).u(), 0.001);
        }
        assertEquals(0.1875, area, 0.001);
    }

    private static Model read(String... faces) {
        List<String> lines = new ArrayList<>(SQUARE);
        lines.addAll(List.of(faces));
        return ObjModels.shape(ObjFile.read(lines, true, name -> MATERIALS)).key(Key.key("test:model")).build();
    }

    private static DrawnCube.Corner corner(float x, float y, float u, float v) {
        return new DrawnCube.Corner(new Vector3f(x, y, 0), u, v);
    }

    private static void assertVector(float x, float y, float z, Vector3Float actual) {
        assertEquals(x, actual.x(), 0.01);
        assertEquals(y, actual.y(), 0.01);
        assertEquals(z, actual.z(), 0.01);
    }
}
