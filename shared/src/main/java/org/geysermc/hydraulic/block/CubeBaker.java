package org.geysermc.hydraulic.block;

import org.geysermc.hydraulic.renderer.DrawnCube;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.ElementRotation;
import team.unnamed.creative.texture.TextureUV;

import java.util.EnumMap;
import java.util.Map;

/**
 * Turns what renderers draw into the elements of a model.
 */
final class CubeBaker {
    private static final float BLOCK_SIZE = 16;
    private static final float MIN_SCALE = 1.0E-4f;
    private static final float MIN_AREA = 1.0E-7f;
    private static final float MIN_ANGLE = 0.01f;

    private CubeBaker() {
    }

    /**
     * Turns a cube into an element. Those are always straight before their rotation is applied, so the cube is rotated
     * by as little as possible for its faces to stay on the side of the block that they are closest to.
     *
     * @param cube the cube
     * @param texture the texture slot of the faces
     * @param tintIndex the tint index of the faces
     * @return the element, or null if there is nothing to see
     */
    @Nullable
    static Element bake(@NotNull DrawnCube cube, @NotNull String texture, int tintIndex) {
        Matrix3f linear = cube.pose().get3x3(new Matrix3f());
        Vector3f scale = new Vector3f(column(linear, 0).length(), column(linear, 1).length(), column(linear, 2).length());
        if (Math.min(scale.x, Math.min(scale.y, scale.z)) < MIN_SCALE) {
            return null;
        }

        Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
        Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);
        for (DrawnCube.Face face : cube.faces()) {
            for (DrawnCube.Corner corner : face.corners()) {
                min.min(corner.position());
                max.max(corner.position());
            }
        }

        Matrix3f rotation = linear.scale(1 / scale.x, 1 / scale.y, 1 / scale.z);
        Matrix3f straightened = straighten(rotation);
        Vector3f center = min.add(max, new Vector3f()).div(2);

        Map<CubeFace, ElementFace> faces = new EnumMap<>(CubeFace.class);
        for (DrawnCube.Face face : cube.faces()) {
            Vector3f[] positions = new Vector3f[4];
            for (int i = 0; i < positions.length; i++) {
                positions[i] = straightened.transform(face.corners().get(i).position().sub(center, new Vector3f()).mul(scale));
            }
            addFace(faces, face, positions, straightened.determinant() < 0, texture, tintIndex);
        }
        if (faces.isEmpty()) {
            return null;
        }

        Vector3f size = straightened.transform(max.sub(min).mul(scale)).absolute().mul(BLOCK_SIZE);
        Vector3Float origin = vector(cube.pose().transformPosition(center).mul(BLOCK_SIZE));
        Vector3Float half = vector(size.div(2));
        Vector3Float angles = ElementBaker.angles(rotation.mul(straightened.transpose(new Matrix3f()), new Matrix3f()));
        return Element.element()
                .from(ElementBaker.clamp(origin.subtract(half)))
                .to(ElementBaker.clamp(origin.add(half)))
                .rotation(isZero(angles) ? null : new ElementRotation(origin, angles, false))
                .faces(faces)
                .build();
    }

    /**
     * Gets the closest matrix to a rotation that only swaps or flips axes.
     */
    private static Matrix3f straighten(Matrix3f rotation) {
        Matrix3f straight = new Matrix3f().zero();
        boolean[] used = new boolean[3];
        for (int i = 0; i < 3; i++) {
            Vector3f axis = column(rotation, i);
            int closest = -1;
            for (int j = 0; j < 3; j++) {
                if (!used[j] && (closest < 0 || Math.abs(axis.get(j)) > Math.abs(axis.get(closest)) + MIN_SCALE)) {
                    closest = j;
                }
            }

            used[closest] = true;
            straight.setColumn(i, new Vector3f().setComponent(closest, axis.get(closest) < 0 ? -1 : 1));
        }

        // What is left has to be a rotation that doesn't turn the cube inside out
        if (straight.determinant() * rotation.determinant() < 0) {
            straight.setColumn(2, column(straight, 2).negate());
        }
        return straight;
    }

    private static void addFace(Map<CubeFace, ElementFace> faces, DrawnCube.Face face, Vector3f[] positions, boolean flipped, String texture, int tintIndex) {
        Vector3f normal = positions[1].sub(positions[0], new Vector3f()).cross(positions[2].sub(positions[1], new Vector3f()));
        if (normal.length() < MIN_AREA) {
            return;
        }

        CubeFace direction = ElementBaker.facing(vector((flipped ? normal.negate() : normal).normalize()));
        Vector3Float up = ElementBaker.up(direction);
        Vector3Float right = up.crossProduct(ElementBaker.normal(direction));
        DrawnCube.Corner topLeft = null;
        DrawnCube.Corner topRight = null;
        DrawnCube.Corner bottomLeft = null;
        DrawnCube.Corner bottomRight = null;
        for (int i = 0; i < positions.length; i++) {
            Vector3Float position = vector(positions[i]);
            DrawnCube.Corner corner = face.corners().get(i);
            if (position.dot(up) > 0) {
                topLeft = position.dot(right) < 0 ? corner : topLeft;
                topRight = position.dot(right) < 0 ? topRight : corner;
            } else {
                bottomLeft = position.dot(right) < 0 ? corner : bottomLeft;
                bottomRight = position.dot(right) < 0 ? bottomRight : corner;
            }
        }
        if (topLeft == null || topRight == null || bottomLeft == null || bottomRight == null) {
            return;
        }

        // The texture is upright if it stays at the same height from left to right, but can still be flipped
        boolean upright = Math.abs(topLeft.v() - topRight.v()) <= Math.abs(topLeft.u() - topRight.u());
        TextureUV uv = upright
                ? TextureUV.uv(topLeft.u(), topLeft.v(), bottomRight.u(), bottomRight.v())
                : TextureUV.uv(topRight.u(), topRight.v(), bottomLeft.u(), bottomLeft.v());
        faces.put(direction, ElementFace.face(uv, "#" + texture, null, upright ? 0 : 90, tintIndex));
    }

    private static Vector3f column(Matrix3f matrix, int column) {
        return matrix.getColumn(column, new Vector3f());
    }

    private static boolean isZero(Vector3Float angles) {
        return Math.abs(angles.x()) < MIN_ANGLE && Math.abs(angles.y()) < MIN_ANGLE && Math.abs(angles.z()) < MIN_ANGLE;
    }

    private static Vector3Float vector(Vector3f vector) {
        return new Vector3Float(vector.x, vector.y, vector.z);
    }
}
