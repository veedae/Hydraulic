package org.geysermc.hydraulic.block.obj;

import org.jetbrains.annotations.NotNull;
import org.joml.Vector3f;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The faces of an {@code .obj} file.
 *
 * @param faces the faces
 */
public record ObjFile(@NotNull List<Face> faces) {
    /**
     * A flat face with any number of corners.
     *
     * @param texture the texture or, starting with a {@code #}, the texture variable
     * @param corners the corners, counterclockwise when looking at the face
     */
    public record Face(@NotNull String texture, @NotNull List<Corner> corners) {
    }

    /**
     * A corner of a face.
     *
     * @param position the position, where a block is 1 wide
     * @param u the horizontal position on the texture, where the texture is 1 wide
     * @param v the vertical position on the texture, where the texture is 1 high
     */
    public record Corner(@NotNull Vector3f position, float u, float v) {
    }

    /**
     * Reads an {@code .obj} file and the material files next to it.
     *
     * @param file the file
     * @param flipV whether the vertical position on the texture counts from the bottom
     * @return the faces in the file
     * @throws IOException if one of the files can't be read
     */
    @NotNull
    public static ObjFile read(@NotNull Path file, boolean flipV) throws IOException {
        List<Vector3f> positions = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        Map<String, String> textures = new HashMap<>();
        String texture = null;
        List<Face> faces = new ArrayList<>();

        for (String line : Files.readAllLines(file)) {
            String[] words = line.strip().split("\\s+");
            switch (words[0]) {
                case "mtllib" -> textures.putAll(readTextures(file.resolveSibling(words[1])));
                case "usemtl" -> texture = textures.get(words[1]);
                case "v" -> positions.add(new Vector3f(Float.parseFloat(words[1]), Float.parseFloat(words[2]), Float.parseFloat(words[3])));
                case "vt" -> {
                    float v = Float.parseFloat(words[2]);
                    uvs.add(new float[] { Float.parseFloat(words[1]), flipV ? 1 - v : v });
                }
                case "f" -> {
                    // Faces without a texture can't be drawn
                    if (texture != null) {
                        faces.add(new Face(texture, corners(words, positions, uvs)));
                    }
                }
                default -> { } // Names, normals and smoothing
            }
        }

        return new ObjFile(faces);
    }

    /**
     * Reads which texture each material uses.
     */
    private static Map<String, String> readTextures(Path file) throws IOException {
        Map<String, String> textures = new HashMap<>();
        String material = null;
        for (String line : Files.readAllLines(file)) {
            String[] words = line.strip().split("\\s+");
            switch (words[0]) {
                case "newmtl" -> material = words[1];
                case "map_Kd" -> textures.put(material, words[1]);
                default -> { } // Colors and lighting
            }
        }
        return textures;
    }

    private static List<Corner> corners(String[] words, List<Vector3f> positions, List<float[]> uvs) {
        List<Corner> corners = new ArrayList<>();
        for (int i = 1; i < words.length; i++) {
            String[] indices = words[i].split("/");
            boolean hasUv = indices.length > 1 && !indices[1].isEmpty();
            float[] uv = hasUv ? get(uvs, indices[1]) : new float[2];
            corners.add(new Corner(get(positions, indices[0]), uv[0], uv[1]));
        }
        return corners;
    }

    /**
     * Gets what an index points at, which counts from 1, or from the end if it's negative.
     */
    private static <T> T get(List<T> values, String index) {
        int i = Integer.parseInt(index);
        return values.get(i > 0 ? i - 1 : values.size() + i);
    }
}
