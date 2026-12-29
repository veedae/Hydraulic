package org.geysermc.hydraulic.renderer;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/**
 * A cube that a mod drew.
 *
 * @param texture the texture, as used in models
 * @param color the color the texture is multiplied by, as {@code 0xRRGGBB}
 * @param pose where the cube is in the block, which is one unit big
 * @param faces the faces of the cube that were drawn
 */
public record DrawnCube(@NotNull Identifier texture, int color, @NotNull Matrix4f pose, @NotNull List<Face> faces) {
    private static final float MIN_LENGTH = 1.0E-4f;
    private static final float MAX_SKEW = 0.01f;

    /**
     * Makes a cube out of a single face, which can be turned in any way.
     *
     * @param texture the texture, as used in models
     * @param color the color the texture is multiplied by, as {@code 0xRRGGBB}
     * @param corners the corners of the face in the block
     * @return the cube, or null if the face isn't a rectangle
     */
    @Nullable
    public static DrawnCube ofFace(@NotNull Identifier texture, int color, @NotNull List<Corner> corners) {
        Vector3f start = corners.getFirst().position();
        Vector3f first = corners.get(1).position().sub(start, new Vector3f());
        Vector3f second = corners.get(2).position().sub(corners.get(1).position(), new Vector3f());
        Vector3f end = corners.getLast().position().sub(start, new Vector3f());
        if (first.length() < MIN_LENGTH || second.length() < MIN_LENGTH || !end.equals(second, MIN_LENGTH)
                || Math.abs(first.angleCos(second)) > MAX_SKEW) {
            return null;
        }

        first.normalize();
        second.normalize();
        Matrix4f pose = new Matrix4f(new Matrix3f(first, second, first.cross(second, new Vector3f()))).setTranslation(start);
        Matrix4f inverse = pose.invert(new Matrix4f());
        return new DrawnCube(texture, color, pose, List.of(new Face(corners.stream()
                .map(corner -> new Corner(inverse.transformPosition(corner.position(), new Vector3f()), corner.u(), corner.v()))
                .toList())));
    }

    /**
     * A face of a cube.
     *
     * @param corners the four corners, counterclockwise when looking at the face from outside of the cube
     */
    public record Face(@NotNull List<Corner> corners) {
    }

    /**
     * A corner of a face.
     *
     * @param position the position before the pose of the cube is applied
     * @param u the horizontal position on the texture, from 0 to 1
     * @param v the vertical position on the texture, from 0 to 1
     */
    public record Corner(@NotNull Vector3f position, float u, float v) {
    }
}
