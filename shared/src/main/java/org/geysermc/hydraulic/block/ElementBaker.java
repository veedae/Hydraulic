package org.geysermc.hydraulic.block;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import team.unnamed.creative.base.Axis3D;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.ElementRotation;
import team.unnamed.creative.texture.TextureUV;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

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
     * @param rotation the rotation
     * @return the rotated elements
     */
    @NotNull
    public static List<Element> rotate(@NotNull List<Element> elements, @NotNull ModelRotation rotation) {
        if (rotation.x() == 0 && rotation.y() == 0 && rotation.z() == 0) {
            return elements;
        }

        return elements.stream().map(element -> rotate(element, rotation)).toList();
    }

    /**
     * Turns an element by 45 degrees clockwise around the center of the block, seen from above.
     *
     * @param element the prepared element
     * @param stretched the axis the element is stretched on before turning it, so what went from
     *                  the center to a side of the block goes to the corner afterwards
     * @return the turned element
     */
    @NotNull
    public static Element turnDiagonally(@NotNull Element element, @NotNull Axis3D stretched) {
        Matrix3f turn = new Matrix3f()
                .rotationY((float) Math.toRadians(-45))
                .scale(vector(Vector3Float.ONE.with(stretched, (float) Math.sqrt(2))));
        return transform(element, turn, BLOCK_CENTER);
    }

    /**
     * Stretches an element, or makes it smaller.
     *
     * @param element the prepared element
     * @param scale how much to stretch it by on each axis
     * @param center the point that stays in place
     * @return the stretched element
     */
    @NotNull
    static Element scale(@NotNull Element element, @NotNull Vector3Float scale, @NotNull Vector3Float center) {
        if (element.rotation() != null) {
            return transform(element, new Matrix3f().scaling(vector(scale)), center);
        }

        return element.toBuilder()
                .from(element.from().subtract(center).multiply(scale).add(center))
                .to(element.to().subtract(center).multiply(scale).add(center))
                .build();
    }

    /**
     * Transforms an element. Its edges can stop being at right angles, so they only stay as close as possible to where they go.
     */
    private static Element transform(Element element, Matrix3f transform, Vector3Float centerOfTransform) {
        ElementRotation rotation = element.rotation();
        Vector3f origin = vector(rotation == null ? centerOfTransform : rotation.origin());
        Vector3f center = vector(centerOfTransform);

        Matrix3f edges = rotation == null ? transform : transform.mul(matrix(rotation), new Matrix3f());
        Vector3f size = vector(element.to().subtract(element.from()));
        Matrix3f turned = straighten(edges, size);
        Vector3f turnedSize = new Vector3f();
        for (int axis = 0; axis < 3; axis++) {
            float scale = turned.getColumn(axis, new Vector3f()).dot(edges.getColumn(axis, new Vector3f()));
            turnedSize.setComponent(axis, size.get(axis) * scale);
        }

        Vector3f turnedOrigin = transform.transform(origin.sub(center, new Vector3f())).add(center);
        Vector3f middle = size.mul(0.5f, new Vector3f()).add(vector(element.from())).sub(origin);
        Vector3f from = turned.transpose(new Matrix3f()).transform(edges.transform(middle)).sub(turnedSize.mul(0.5f, new Vector3f())).add(turnedOrigin);

        boolean upright = rotation == null || rotation.rotation().x() == 0 && rotation.rotation().z() == 0;
        Vector3Float angles = upright ? new Vector3Float(0, (float) Math.toDegrees(Math.atan2(-turned.m02(), turned.m00())), 0) : angles(turned);
        return element.toBuilder()
                .from(vector(from))
                .to(vector(from.add(turnedSize)))
                .rotation(new ElementRotation(vector(turnedOrigin), angles, false))
                .build();
    }

    /**
     * Gets where the corners of an element are.
     *
     * @param element the prepared element
     * @return the corners
     */
    @NotNull
    static List<Vector3Float> corners(@NotNull Element element) {
        ElementRotation rotation = element.rotation();
        Matrix4f pose = new Matrix4f();
        if (rotation != null) {
            Vector3f origin = vector(rotation.origin());
            pose.translate(origin).mul(new Matrix4f(matrix(rotation))).translate(origin.negate());
        }

        List<Vector3Float> corners = new ArrayList<>();
        for (Vector3Float x : List.of(element.from(), element.to())) {
            for (Vector3Float y : List.of(element.from(), element.to())) {
                for (Vector3Float z : List.of(element.from(), element.to())) {
                    corners.add(vector(pose.transformPosition(new Vector3f(x.x(), y.y(), z.z()))));
                }
            }
        }
        return corners;
    }

    /**
     * Gets the rotation that is the closest to where the edges of an element go. This is exact for its longest edge,
     * and for all edges of flat elements that stay rectangular.
     */
    private static Matrix3f straighten(Matrix3f edges, Vector3f size) {
        List<Integer> axes = IntStream.range(0, 3).boxed()
                .sorted(Comparator.comparingDouble(axis -> -size.get(axis) * edges.getColumn(axis, new Vector3f()).length()))
                .toList();
        int first = axes.get(0);
        int second = axes.get(1);
        int third = axes.get(2);

        Vector3f longest = edges.getColumn(first, new Vector3f()).normalize();
        Vector3f middle = edges.getColumn(second, new Vector3f());
        middle.sub(longest.mul(middle.dot(longest), new Vector3f())).normalize();
        Vector3f shortest = longest.cross(middle, new Vector3f()).mul((second - first + 3) % 3 == 1 ? 1 : -1);
        return new Matrix3f().setColumn(first, longest).setColumn(second, middle).setColumn(third, shortest);
    }

    private static Element rotate(Element element, ModelRotation rotation) {
        Map<CubeFace, ElementFace> faces = new EnumMap<>(CubeFace.class);
        for (Map.Entry<CubeFace, ElementFace> entry : element.faces().entrySet()) {
            Vector3Float normal = rotate(normal(entry.getKey()), Vector3Float.ZERO, rotation);
            Vector3Float up = rotate(up(entry.getKey()), Vector3Float.ZERO, rotation);
            CubeFace direction = facing(normal);
            int turns = textureTurns(direction, up);

            ElementFace face = entry.getValue();
            CubeFace cullFace = face.cullFace() == null ? null : facing(rotate(normal(face.cullFace()), Vector3Float.ZERO, rotation));
            faces.put(direction, ElementFace.face(
                    rotation.uvLock() ? rotate(face.uv(), turns) : face.uv(),
                    face.texture(),
                    cullFace,
                    rotation.uvLock() ? face.rotation() : (face.rotation() + turns * 90) % 360,
                    face.tintIndex()
            ));
        }

        Vector3Float from = rotate(element.from(), BLOCK_CENTER, rotation);
        Vector3Float to = rotate(element.to(), BLOCK_CENTER, rotation);
        return element.toBuilder()
                .from(min(from, to))
                .to(max(from, to))
                .rotation(rotate(element.rotation(), rotation))
                .faces(faces)
                .build();
    }

    @Nullable
    private static ElementRotation rotate(@Nullable ElementRotation elementRotation, ModelRotation rotation) {
        if (elementRotation == null) {
            return null;
        }

        ElementRotation rotated = elementRotation.origin(rotate(elementRotation.origin(), BLOCK_CENTER, rotation));
        Vector3Float angles = elementRotation.rotation();
        if (isSingleAxis(angles)) {
            return rotated.rotation(rotate(angles, Vector3Float.ZERO, rotation));
        }

        // The axes are applied in order, so with multiple the angles have to be worked out again
        Matrix3f turn = new Matrix3f()
                .rotationZ((float) Math.toRadians(-rotation.z()))
                .rotateY((float) Math.toRadians(-rotation.y()))
                .rotateX((float) Math.toRadians(-rotation.x()));
        return rotated.rotation(angles(new Matrix3f(turn).mul(matrix(elementRotation)).mul(turn.transpose(new Matrix3f()))));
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
                .from(element.from().subtract(origin).multiply(scale).add(origin))
                .to(element.to().subtract(origin).multiply(scale).add(origin))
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
     * Rotates a point around a center the same way Java does. A quarter turn on X maps (y, z) to (z, -y),
     * one on Y maps (x, z) to (-z, x) and one on Z maps (x, y) to (y, -x).
     */
    private static Vector3Float rotate(Vector3Float vector, Vector3Float center, ModelRotation rotation) {
        Vector3Float v = vector.subtract(center);
        for (int i = 0; i < rotation.x() / 90; i++) {
            v = new Vector3Float(v.x(), v.z(), -v.y());
        }

        for (int i = 0; i < rotation.y() / 90; i++) {
            v = new Vector3Float(-v.z(), v.y(), v.x());
        }

        for (int i = 0; i < rotation.z() / 90; i++) {
            v = new Vector3Float(v.y(), -v.x(), v.z());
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

    static Vector3Float normal(CubeFace face) {
        return Vector3Float.ZERO.with(face.axis(), face.factor());
    }

    /**
     * Gets the direction the top of a face's texture points to by default.
     */
    static Vector3Float up(CubeFace face) {
        return switch (face) {
            case UP -> new Vector3Float(0, 0, -1);
            case DOWN -> new Vector3Float(0, 0, 1);
            default -> new Vector3Float(0, 1, 0);
        };
    }

    static CubeFace facing(Vector3Float direction) {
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

    static Vector3Float angles(Matrix3f matrix) {
        Vector3f radians = matrix.getEulerAnglesZYX(new Vector3f());
        return new Vector3Float((float) Math.toDegrees(radians.x), (float) Math.toDegrees(radians.y), (float) Math.toDegrees(radians.z));
    }

    private static Vector3f vector(Vector3Float vector) {
        return new Vector3f(vector.x(), vector.y(), vector.z());
    }

    private static Vector3Float vector(Vector3f vector) {
        return new Vector3Float(vector.x, vector.y, vector.z);
    }

    private static float maxComponent(Vector3f vector) {
        return Math.max(Math.max(Math.abs(vector.x), Math.abs(vector.y)), Math.abs(vector.z));
    }

    private static Vector3Float min(Vector3Float a, Vector3Float b) {
        return new Vector3Float(Math.min(a.x(), b.x()), Math.min(a.y(), b.y()), Math.min(a.z(), b.z()));
    }

    private static Vector3Float max(Vector3Float a, Vector3Float b) {
        return new Vector3Float(Math.max(a.x(), b.x()), Math.max(a.y(), b.y()), Math.max(a.z(), b.z()));
    }
}
