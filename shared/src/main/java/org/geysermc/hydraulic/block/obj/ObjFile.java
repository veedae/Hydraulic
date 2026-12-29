package org.geysermc.hydraulic.block.obj;

import org.geysermc.hydraulic.renderer.DrawnCube;
import org.jetbrains.annotations.NotNull;
import org.joml.Vector3f;
import team.unnamed.creative.model.ElementFace;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Reads OBJ files, which have the faces of a model instead of cubes.
 */
final class ObjFile {
    private static final Material NO_MATERIAL = new Material("", ElementFace.DEFAULT_TINT_INDEX);

    private ObjFile() {
    }

    /**
     * Reads the faces.
     *
     * @param lines the lines of the file
     * @param flipped whether textures are upside down
     * @param materials gets the materials in a file by their name
     * @return the faces, without those that have no texture
     */
    @NotNull
    static List<Face> read(@NotNull List<String> lines, boolean flipped, @NotNull Function<String, Map<String, Material>> materials) {
        List<Vector3f> positions = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        Map<String, Material> known = new HashMap<>();
        Material material = NO_MATERIAL;
        List<Face> faces = new ArrayList<>();
        for (String line : lines) {
            String[] parts = line.strip().split("\\s+");
            switch (parts[0]) {
                case "mtllib" -> known.putAll(materials.apply(parts[1]));
                case "usemtl" -> material = known.getOrDefault(parts[1], NO_MATERIAL);
                case "v" -> positions.add(new Vector3f(Float.parseFloat(parts[1]), Float.parseFloat(parts[2]), Float.parseFloat(parts[3])));
                case "vt" -> {
                    float v = Float.parseFloat(parts[2]);
                    uvs.add(new float[] {Float.parseFloat(parts[1]), flipped ? 1 - v : v});
                }
                case "f" -> {
                    if (material.texture().isEmpty()) {
                        continue;
                    }

                    List<DrawnCube.Corner> corners = new ArrayList<>();
                    for (int i = 1; i < parts.length; i++) {
                        String[] indices = parts[i].split("/");
                        float[] uv = indices.length > 1 && !indices[1].isEmpty() ? get(uvs, indices[1]) : new float[2];
                        corners.add(new DrawnCube.Corner(get(positions, indices[0]), uv[0], uv[1]));
                    }
                    faces.add(new Face(material, corners));
                }
                default -> {
                    // Comments, names, and normals that follow from the corners
                }
            }
        }
        return faces;
    }

    /**
     * Reads the materials that faces can have.
     *
     * @param lines the lines of the file
     * @return the materials, by their name
     */
    @NotNull
    static Map<String, Material> readMaterials(@NotNull List<String> lines) {
        Map<String, Material> materials = new HashMap<>();
        String name = "";
        for (String line : lines) {
            String[] parts = line.strip().split("\\s+");
            Material material = materials.getOrDefault(name, NO_MATERIAL);
            switch (parts[0]) {
                case "newmtl" -> name = parts[1];
                case "map_Kd" -> materials.put(name, new Material(parts[parts.length - 1], material.tintIndex()));
                case "forge_TintIndex", "neoforge_TintIndex" -> materials.put(name, new Material(material.texture(), Integer.parseInt(parts[1])));
                default -> {
                    // Lighting, which works differently in the game
                }
            }
        }
        return materials;
    }

    // Counts from one, or from the end if it is negative
    private static <T> T get(List<T> values, String index) {
        int number = Integer.parseInt(index);
        return values.get(number < 0 ? values.size() + number : number - 1);
    }

    /**
     * What a face looks like.
     *
     * @param texture the texture, either as its key or as a slot that starts with {@code #}
     * @param tintIndex the tint index
     */
    record Material(@NotNull String texture, int tintIndex) {
    }

    /**
     * A flat face, with any number of corners.
     *
     * @param material what it looks like
     * @param corners the corners, counterclockwise when looking at the face
     */
    record Face(@NotNull Material material, @NotNull List<DrawnCube.Corner> corners) {
    }
}
