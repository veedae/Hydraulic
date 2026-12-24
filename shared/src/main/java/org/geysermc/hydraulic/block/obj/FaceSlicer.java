package org.geysermc.hydraulic.block.obj;

import net.minecraft.core.Direction;
import org.geysermc.hydraulic.block.RotationBaker;
import org.geysermc.hydraulic.block.obj.ObjFile.Corner;
import org.geysermc.hydraulic.util.RotationUtil;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.ElementRotation;
import team.unnamed.creative.texture.TextureUV;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Makes flat elements out of a face, as blocks can only be made of boxes on Bedrock.
 * A rectangle becomes one element. Other shapes are cut into strips, which are about a pixel wide where a side is slanted.
 */
final class FaceSlicer {
    private static final float BLOCK_SIZE = 16;
    private static final float SMALLEST_SIZE = 0.01f;

    private final Vector3f start;
    // The directions on the plane of the face, with the way it faces as the Y axis
    private final Matrix3f axes;
    // The same directions for an element that isn't tilted, and how far the elements have to be tilted from there
    private final Matrix3f straightAxes;
    private final Vector3Float tilt;
    private final CubeFace side;
    private final String texture;
    private final int textureRotation;
    private final List<Point> outline;
    private final List<Element> elements = new ArrayList<>();

    private FaceSlicer(List<Corner> corners, String texture, Vector3f normal) {
        this.start = corners.getFirst().position();
        Vector3f x = horizontal(corners, normal);
        Vector3f z = x.cross(normal, new Vector3f());
        this.axes = new Matrix3f(x, normal, z);

        Direction facing = Direction.getApproximateNearest(normal.x, normal.y, normal.z);
        Vector3f straightY = facing.step();
        Vector3f flatX = straightY.mul(-x.dot(straightY), new Vector3f()).add(x);
        Vector3f straightX = Direction.getApproximateNearest(flatX.x, flatX.y, flatX.z).step();
        Vector3f straightZ = straightX.cross(straightY, new Vector3f());
        this.straightAxes = new Matrix3f(straightX, straightY, straightZ);
        this.tilt = RotationUtil.angles(this.axes.mul(this.straightAxes.transpose(new Matrix3f()), new Matrix3f()));

        this.side = CubeFace.valueOf(facing.name());
        this.texture = texture;
        this.textureRotation = RotationBaker.turn(this.side, new Vector3Float(-straightZ.x, -straightZ.y, -straightZ.z));
        this.outline = corners.stream().map(corner -> {
            Vector3f position = corner.position().sub(this.start, new Vector3f()).mul(BLOCK_SIZE);
            return new Point(position.dot(x), position.dot(z), corner.u(), corner.v());
        }).toList();
    }

    /**
     * Slices a face into elements.
     *
     * @param corners the corners of the face
     * @param texture the texture variable of the face, starting with a {@code #}
     * @return the elements, which are empty if the face has no surface
     */
    @NotNull
    static List<Element> slice(@NotNull List<Corner> corners, @NotNull String texture) {
        Vector3f normal = normal(corners);
        if (!normal.isFinite()) {
            return List.of();
        }

        FaceSlicer slicer = new FaceSlicer(corners, texture, normal);
        slicer.slice();
        return slicer.elements;
    }

    private static Vector3f normal(List<Corner> corners) {
        Vector3f start = corners.getFirst().position();
        Vector3f normal = new Vector3f();
        for (int i = 2; i < corners.size(); i++) {
            Vector3f a = corners.get(i - 1).position().sub(start, new Vector3f());
            Vector3f b = corners.get(i).position().sub(start, new Vector3f());
            normal.add(a.cross(b));
        }
        return normal.normalize();
    }

    /**
     * Picks the X axis: the direction along or away from one of the sides that is closest to the texture's X axis.
     * This keeps both the sides and the texture straight.
     */
    private static Vector3f horizontal(List<Corner> corners, Vector3f normal) {
        Vector3f textureX = new Vector3f();
        Vector3f textureY = new Vector3f();
        List<Vector3f> directions = new ArrayList<>();
        for (int i = 0; i < corners.size(); i++) {
            Corner from = corners.get(i);
            Corner to = corners.get((i + 1) % corners.size());
            Vector3f along = to.position().sub(from.position(), new Vector3f());
            Vector3f away = along.cross(normal, new Vector3f());
            // Added up over all sides, this is the direction the position on the texture grows in
            textureX.fma(from.u() + to.u(), away);
            textureY.fma(from.v() + to.v(), away);

            if (along.length() * BLOCK_SIZE > SMALLEST_SIZE) {
                along.normalize();
                away.normalize();
                directions.addAll(List.of(along, away, along.negate(new Vector3f()), away.negate(new Vector3f())));
            }
        }

        boolean hasTextureX = textureX.length() > textureY.length() * SMALLEST_SIZE;
        Vector3f target = hasTextureX ? textureX : normal.cross(textureY, textureX);
        return directions.stream().max(Comparator.comparing(target::dot)).orElseThrow();
    }

    private void slice() {
        List<Side> sides = new ArrayList<>();
        for (int i = 0; i < this.outline.size(); i++) {
            sides.add(Side.between(this.outline.get(i), this.outline.get((i + 1) % this.outline.size())));
        }

        // Between two corners, the face always has the same side on the left and on the right
        List<Float> corners = this.outline.stream().map(Point::z).sorted().toList();
        for (int i = 1; i < corners.size(); i++) {
            float top = corners.get(i - 1);
            float bottom = corners.get(i);
            if (bottom - top < SMALLEST_SIZE) {
                continue;
            }

            float middle = (top + bottom) / 2;
            List<Side> passing = sides.stream()
                    .filter(side -> side.passes(middle))
                    .sorted(Comparator.comparing(side -> side.at(middle).x))
                    .toList();
            this.fill(passing.getFirst(), passing.getLast(), top, bottom);
        }
    }

    /**
     * Fills the space between two sides.
     */
    private void fill(Side left, Side right, float top, float bottom) {
        // Strips never need to be narrower than how far the sides move
        float slant = Math.max(left.width(top, bottom), right.width(top, bottom));
        int strips = Math.max(1, (int) Math.ceil(Math.min(slant, bottom - top) - SMALLEST_SIZE));
        float height = (bottom - top) / strips;
        for (int i = 0; i < strips; i++) {
            float from = top + height * i;
            float to = from + height;
            Point start = left.at((from + to) / 2);
            Point end = right.at((from + to) / 2);
            if (end.x - start.x > SMALLEST_SIZE) {
                float startV = left.at(from).towards(right.at(from), 0.5f).v;
                float endV = left.at(to).towards(right.at(to), 0.5f).v;
                this.add(new Point(start.x, from, start.u, startV), new Point(end.x, to, end.u, endV));
            }
        }
    }

    private void add(Point start, Point end) {
        Vector3f center = new Vector3f((start.x + end.x) / 2, 0, (start.z + end.z) / 2);
        this.axes.transform(center).fma(BLOCK_SIZE, this.start);
        Vector3f halfSize = new Vector3f(end.x - start.x, 0, end.z - start.z).div(2);
        this.straightAxes.transform(halfSize).absolute();

        this.elements.add(Element.element()
                .from(center.x - halfSize.x, center.y - halfSize.y, center.z - halfSize.z)
                .to(center.x + halfSize.x, center.y + halfSize.y, center.z + halfSize.z)
                .rotation(new ElementRotation(new Vector3Float(center.x, center.y, center.z), this.tilt, false))
                .faces(Map.of(this.side, ElementFace.face(
                        TextureUV.uv(start.u, start.v, end.u, end.v), this.texture, null, this.textureRotation, ElementFace.DEFAULT_TINT_INDEX
                )))
                .build());
    }

    /**
     * A point on the plane of the face, in pixels, and what is there on the texture.
     */
    private record Point(float x, float z, float u, float v) {
        private Point towards(Point other, float amount) {
            return new Point(
                    this.x + (other.x - this.x) * amount,
                    this.z + (other.z - this.z) * amount,
                    this.u + (other.u - this.u) * amount,
                    this.v + (other.v - this.v) * amount
            );
        }
    }

    /**
     * A side of the face, going down.
     */
    private record Side(Point start, Point end) {
        private static Side between(Point a, Point b) {
            return a.z <= b.z ? new Side(a, b) : new Side(b, a);
        }

        private boolean passes(float z) {
            return this.start.z < z && z < this.end.z;
        }

        private Point at(float z) {
            return this.start.towards(this.end, (z - this.start.z) / (this.end.z - this.start.z));
        }

        private float width(float top, float bottom) {
            return Math.abs(this.at(bottom).x - this.at(top).x);
        }
    }
}
