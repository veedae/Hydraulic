package org.geysermc.hydraulic.block;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import team.unnamed.creative.base.Axis3D;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.ElementRotation;
import team.unnamed.creative.texture.TextureUV;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Bakes the parts of a Java model that Bedrock geometry has no equivalent for into its elements.
 */
public final class ElementBaker {
    private static final Vector3Float BLOCK_CENTER = new Vector3Float(8, 8, 8);

    /**
     * Prepares elements for being converted to Bedrock geometry, without changing how they look.
     *
     * @param elements the elements of a stitched model
     * @return the elements, which all have UVs, aren't rescaled and don't have their start and end swapped
     */
    @NotNull
    public static List<Element> prepare(@NotNull List<Element> elements) {
        return elements.stream()
                .map(DefaultUvs::fill)
                .map(ElementBaker::rescale)
                .flatMap(element -> splitInverted(element).stream())
                .toList();
    }

    /**
     * Rotates elements by the rotation of a blockstate variant.
     *
     * @param elements the prepared elements
     * @param x the variant X rotation
     * @param y the variant Y rotation
     * @param uvLock whether the textures stay in place, instead of rotating along with the elements
     * @return the rotated elements
     */
    @NotNull
    public static List<Element> rotate(@NotNull List<Element> elements, int x, int y, boolean uvLock) {
        int xTurns = Math.floorMod(x / 90, 4);
        int yTurns = Math.floorMod(y / 90, 4);
        if (xTurns == 0 && yTurns == 0) {
            return elements;
        }

        return elements.stream().map(element -> rotate(element, xTurns, yTurns, uvLock)).toList();
    }

    private static Element rotate(Element element, int xTurns, int yTurns, boolean uvLock) {
        Map<CubeFace, ElementFace> faces = new EnumMap<>(CubeFace.class);
        for (Map.Entry<CubeFace, ElementFace> entry : element.faces().entrySet()) {
            Vector3Float normal = rotate(normal(entry.getKey()), Vector3Float.ZERO, xTurns, yTurns);
            Vector3Float up = rotate(up(entry.getKey()), Vector3Float.ZERO, xTurns, yTurns);
            CubeFace direction = facing(normal);
            int turns = textureTurns(direction, up);

            ElementFace face = entry.getValue();
            CubeFace cullFace = face.cullFace() == null ? null : facing(rotate(normal(face.cullFace()), Vector3Float.ZERO, xTurns, yTurns));
            faces.put(direction, ElementFace.face(
                    uvLock ? rotate(face.uv(), turns) : face.uv(),
                    face.texture(),
                    cullFace,
                    uvLock ? face.rotation() : (face.rotation() + turns * 90) % 360,
                    face.tintIndex()
            ));
        }

        Vector3Float from = rotate(element.from(), BLOCK_CENTER, xTurns, yTurns);
        Vector3Float to = rotate(element.to(), BLOCK_CENTER, xTurns, yTurns);
        return element.toBuilder()
                .from(min(from, to))
                .to(max(from, to))
                .rotation(rotate(element.rotation(), xTurns, yTurns))
                .faces(faces)
                .build();
    }

    @Nullable
    private static ElementRotation rotate(@Nullable ElementRotation rotation, int xTurns, int yTurns) {
        if (rotation == null) {
            return null;
        }

        ElementRotation rotated = rotation.origin(rotate(rotation.origin(), BLOCK_CENTER, xTurns, yTurns));
        Vector3Float angles = rotation.rotation();
        if (isSingleAxis(angles)) {
            return rotated.rotation(rotate(angles, Vector3Float.ZERO, xTurns, yTurns));
        }

        // The axes are applied in order, so with multiple the angles have to be worked out again
        Matrix3f turn = new Matrix3f().rotationY((float) Math.toRadians(-90 * yTurns)).rotateX((float) Math.toRadians(-90 * xTurns));
        Matrix3f matrix = new Matrix3f(turn).mul(matrix(rotation)).mul(turn.transpose(new Matrix3f()));
        Vector3f radians = matrix.getEulerAnglesZYX(new Vector3f());
        return rotated.rotation(new Vector3Float(
                (float) Math.toDegrees(radians.x),
                (float) Math.toDegrees(radians.y),
                (float) Math.toDegrees(radians.z)
        ));
    }

    private static boolean isSingleAxis(Vector3Float angles) {
        return (angles.x() == 0 ? 0 : 1) + (angles.y() == 0 ? 0 : 1) + (angles.z() == 0 ? 0 : 1) <= 1;
    }

    /**
     * Applies the scale of elements that are stretched to still reach the edges of the block when rotated, e.g. in {@code block/cross}.
     */
    private static Element rescale(Element element) {
        ElementRotation rotation = element.rotation();
        if (rotation == null || !rotation.rescale()) {
            return element;
        }

        Matrix3f matrix = matrix(rotation);
        Vector3Float scale = new Vector3Float(
                1 / maxComponent(matrix.getColumn(0, new Vector3f())),
                1 / maxComponent(matrix.getColumn(1, new Vector3f())),
                1 / maxComponent(matrix.getColumn(2, new Vector3f()))
        );

        Vector3Float origin = rotation.origin();
        return element.toBuilder()
                .from(clamp(element.from().subtract(origin).multiply(scale).add(origin)))
                .to(clamp(element.to().subtract(origin).multiply(scale).add(origin)))
                .rotation(rotation.rescale(false))
                .build();
    }

    /**
     * Java models swap the start and end of an element to turn it inside out, which Bedrock geometry can't do.
     * The faces of these are split into flat elements that face the other way instead.
     */
    private static List<Element> splitInverted(Element element) {
        Vector3Float from = element.from();
        Vector3Float to = element.to();
        Vector3Float flip = new Vector3Float(from.x() > to.x() ? -1 : 1, from.y() > to.y() ? -1 : 1, from.z() > to.z() ? -1 : 1);
        if (flip.equals(Vector3Float.ONE)) {
            return List.of(element);
        }

        List<Element> elements = new ArrayList<>();
        for (Map.Entry<CubeFace, ElementFace> entry : element.faces().entrySet()) {
            CubeFace face = entry.getKey();
            Vector3Float up = up(face).multiply(flip);
            Vector3Float right = up(face).crossProduct(normal(face)).multiply(flip);
            CubeFace direction = facing(right.crossProduct(up));

            Axis3D axis = face.axis();
            float position = (face.factor() < 0 ? from : to).get(axis);
            ElementFace original = entry.getValue();
            elements.add(element.toBuilder()
                    .from(min(from, to).with(axis, position))
                    .to(max(from, to).with(axis, position))
                    .faces(Map.of(direction, ElementFace.face(
                            original.uv(),
                            original.texture(),
                            original.cullFace(),
                            (original.rotation() + textureTurns(direction, up) * 90) % 360,
                            original.tintIndex()
                    )))
                    .build());
        }

        return elements;
    }

    /**
     * Rotates a point around a center the same way Java does: X first, then Y.
     * A quarter turn on X maps (y, z) to (z, -y), and a quarter turn on Y maps (x, z) to (-z, x).
     */
    private static Vector3Float rotate(Vector3Float vector, Vector3Float center, int xTurns, int yTurns) {
        Vector3Float v = vector.subtract(center);
        for (int i = 0; i < xTurns; i++) {
            v = new Vector3Float(v.x(), v.z(), -v.y());
        }

        for (int i = 0; i < yTurns; i++) {
            v = new Vector3Float(-v.z(), v.y(), v.x());
        }

        return v.add(center);
    }

    /**
     * Rotates a UV around the center of the texture, by the given number of clockwise quarter turns.
     */
    private static TextureUV rotate(TextureUV uv, int turns) {
        TextureUV rotated = uv;
        for (int i = 0; i < turns; i++) {
            rotated = TextureUV.uv(1 - rotated.to().y(), rotated.from().x(), 1 - rotated.from().y(), rotated.to().x());
        }

        return rotated;
    }

    private static Vector3Float normal(CubeFace face) {
        return Vector3Float.ZERO.with(face.axis(), face.factor());
    }

    /**
     * Gets the direction the top of a face's texture points to by default.
     */
    private static Vector3Float up(CubeFace face) {
        return switch (face) {
            case UP -> new Vector3Float(0, 0, -1);
            case DOWN -> new Vector3Float(0, 0, 1);
            default -> new Vector3Float(0, 1, 0);
        };
    }

    private static CubeFace facing(Vector3Float direction) {
        for (CubeFace face : CubeFace.values()) {
            if (direction.dot(normal(face)) > 0.5f) {
                return face;
            }
        }

        throw new IllegalStateException("Could not find the face for direction " + direction);
    }

    /**
     * Gets the clockwise quarter turns that make the top of a face's texture point in the given direction.
     */
    private static int textureTurns(CubeFace face, Vector3Float direction) {
        Vector3Float up = up(face);
        float vertical = direction.dot(up);
        if (Math.abs(vertical) > 0.5f) {
            return vertical > 0 ? 0 : 2;
        }

        return direction.dot(up.crossProduct(normal(face))) > 0 ? 1 : 3;
    }

    private static Matrix3f matrix(ElementRotation rotation) {
        Vector3Float angles = rotation.rotation();
        return new Matrix3f().rotationZYX((float) Math.toRadians(angles.z()), (float) Math.toRadians(angles.y()), (float) Math.toRadians(angles.x()));
    }

    private static float maxComponent(Vector3f vector) {
        return Math.max(Math.max(Math.abs(vector.x), Math.abs(vector.y)), Math.abs(vector.z));
    }

    private static Vector3Float clamp(Vector3Float vector) {
        return max(min(vector, Vector3Float.ONE.multiply(Element.MAX_EXTENT)), Vector3Float.ONE.multiply(Element.MIN_EXTENT));
    }

    private static Vector3Float min(Vector3Float a, Vector3Float b) {
        return new Vector3Float(Math.min(a.x(), b.x()), Math.min(a.y(), b.y()), Math.min(a.z(), b.z()));
    }

    private static Vector3Float max(Vector3Float a, Vector3Float b) {
        return new Vector3Float(Math.max(a.x(), b.x()), Math.max(a.y(), b.y()), Math.max(a.z(), b.z()));
    }
}
