package org.geysermc.hydraulic.block.obj;

import org.geysermc.hydraulic.renderer.DrawnCube;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns faces of any shape into rectangles, which are all that Bedrock can show. Faces that aren't one are cut into
 * thin slices that follow the pixels of the texture.
 */
final class FaceSlicer {
    private static final float SLICE_HEIGHT = 1 / 16f;
    private static final int MAX_SLICES = 8;
    private static final float MIN_LENGTH = 1.0E-4f;

    private FaceSlicer() {
    }

    /**
     * Turns a face into rectangles.
     *
     * @param corners the corners of the face, which has no dents
     * @return the corners of each rectangle
     */
    @NotNull
    static List<List<DrawnCube.Corner>> slice(@NotNull List<DrawnCube.Corner> corners) {
        if (corners.size() == 4 && isRectangle(corners)) {
            return List.of(corners);
        }

        Plane plane = Plane.of(corners);
        if (plane == null) {
            return List.of();
        }

        List<Vector2f> points = corners.stream().map(corner -> plane.flatten(corner.position())).toList();
        float minX = min(points, 0);
        float maxX = max(points, 0);
        float minY = min(points, 1);
        float maxY = max(points, 1);
        // Fewer slices are needed along the shorter side
        boolean sideways = maxX - minX < maxY - minY;
        float start = sideways ? minX : minY;
        float length = sideways ? maxX - minX : maxY - minY;
        int slices = Math.clamp(Math.round(length / SLICE_HEIGHT), 1, MAX_SLICES);

        List<float[]> rectangles = new ArrayList<>();
        for (int i = 0; i < slices; i++) {
            float from = start + length * i / slices;
            float to = start + length * (i + 1) / slices;
            float[] range = range(points, (from + to) / 2, sideways ? 0 : 1);
            if (range[1] - range[0] < MIN_LENGTH) {
                continue;
            }

            float[] previous = rectangles.isEmpty() ? null : rectangles.getLast();
            if (previous != null && Math.abs(previous[2] - range[0]) < MIN_LENGTH && Math.abs(previous[3] - range[1]) < MIN_LENGTH) {
                previous[1] = to;
            } else {
                rectangles.add(new float[] {from, to, range[0], range[1]});
            }
        }

        return rectangles.stream()
                .map(slice -> sideways
                        ? plane.rectangle(slice[0], slice[2], slice[1], slice[3])
                        : plane.rectangle(slice[2], slice[0], slice[3], slice[1]))
                .toList();
    }

    private static boolean isRectangle(List<DrawnCube.Corner> corners) {
        Vector3f first = edge(corners, 0);
        Vector3f second = edge(corners, 1);
        return first.add(edge(corners, 2), new Vector3f()).length() < MIN_LENGTH
                && Math.abs(first.dot(second)) < MIN_LENGTH * Math.max(first.length(), second.length());
    }

    private static Vector3f edge(List<DrawnCube.Corner> corners, int index) {
        return corners.get(index + 1).position().sub(corners.get(index).position(), new Vector3f());
    }

    /**
     * Gets where a line enters and leaves the face.
     *
     * @param axis the axis that has the same position on the whole line
     */
    private static float[] range(List<Vector2f> points, float position, int axis) {
        float min = Float.POSITIVE_INFINITY;
        float max = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < points.size(); i++) {
            Vector2f from = points.get(i);
            Vector2f to = points.get((i + 1) % points.size());
            if (from.get(axis) <= position != to.get(axis) <= position) {
                float progress = (position - from.get(axis)) / (to.get(axis) - from.get(axis));
                float crossing = from.get(1 - axis) + (to.get(1 - axis) - from.get(1 - axis)) * progress;
                min = Math.min(min, crossing);
                max = Math.max(max, crossing);
            }
        }
        return new float[] {min, max};
    }

    private static float min(List<Vector2f> points, int axis) {
        return (float) points.stream().mapToDouble(point -> point.get(axis)).min().orElseThrow();
    }

    private static float max(List<Vector2f> points, int axis) {
        return (float) points.stream().mapToDouble(point -> point.get(axis)).max().orElseThrow();
    }

    /**
     * The plane a face is on, where the texture is straight.
     *
     * @param origin where the plane starts
     * @param right the direction that is to the right
     * @param up the direction that is up
     * @param uv the position on the texture at the origin
     * @param uvRight how the position on the texture changes to the right
     * @param uvUp how the position on the texture changes upwards
     */
    private record Plane(Vector3f origin, Vector3f right, Vector3f up, Vector2f uv, Vector2f uvRight, Vector2f uvUp) {
        @Nullable
        private static Plane of(List<DrawnCube.Corner> corners) {
            DrawnCube.Corner origin = corners.getFirst();
            // The corners that are the furthest apart are the most precise
            Vector3f normal = new Vector3f();
            DrawnCube.Corner second = null;
            DrawnCube.Corner third = null;
            for (int i = 1; i < corners.size() - 1; i++) {
                Vector3f cross = offset(origin, corners.get(i)).cross(offset(origin, corners.get(i + 1)));
                if (cross.length() > normal.length()) {
                    normal = cross;
                    second = corners.get(i);
                    third = corners.get(i + 1);
                }
            }
            if (normal.length() < MIN_LENGTH * MIN_LENGTH) {
                return null;
            }
            normal.normalize();

            Vector2f secondUv = new Vector2f(second.u() - origin.u(), second.v() - origin.v());
            Vector2f thirdUv = new Vector2f(third.u() - origin.u(), third.v() - origin.v());
            Vector3f secondOffset = offset(origin, second);
            Vector3f thirdOffset = offset(origin, third);
            float area = secondUv.x * thirdUv.y - secondUv.y * thirdUv.x;
            // Goes where the texture does. Without one to follow, like when it is a single color, any edge is as good
            Vector3f right = Math.abs(area) < MIN_LENGTH * MIN_LENGTH
                    ? new Vector3f(secondOffset)
                    : secondOffset.mul(thirdUv.y / area, new Vector3f()).sub(thirdOffset.mul(secondUv.y / area, new Vector3f()));
            right.normalize();
            Vector3f up = normal.cross(right, new Vector3f());

            float x1 = secondOffset.dot(right);
            float y1 = secondOffset.dot(up);
            float x2 = thirdOffset.dot(right);
            float y2 = thirdOffset.dot(up);
            float determinant = x1 * y2 - y1 * x2;
            Vector2f uvRight = secondUv.mul(y2, new Vector2f()).sub(thirdUv.mul(y1, new Vector2f())).div(determinant);
            Vector2f uvUp = thirdUv.mul(x1, new Vector2f()).sub(secondUv.mul(x2, new Vector2f())).div(determinant);
            return new Plane(origin.position(), right, up, new Vector2f(origin.u(), origin.v()), uvRight, uvUp);
        }

        private static Vector3f offset(DrawnCube.Corner from, DrawnCube.Corner to) {
            return to.position().sub(from.position(), new Vector3f());
        }

        private Vector2f flatten(Vector3f position) {
            Vector3f offset = position.sub(this.origin, new Vector3f());
            return new Vector2f(offset.dot(this.right), offset.dot(this.up));
        }

        private List<DrawnCube.Corner> rectangle(float minX, float minY, float maxX, float maxY) {
            return List.of(this.corner(minX, minY), this.corner(maxX, minY), this.corner(maxX, maxY), this.corner(minX, maxY));
        }

        private DrawnCube.Corner corner(float x, float y) {
            Vector3f position = new Vector3f(this.origin).fma(x, this.right).fma(y, this.up);
            Vector2f uv = new Vector2f(this.uv).fma(x, this.uvRight).fma(y, this.uvUp);
            // Slices can go a bit past the edges of the face
            return new DrawnCube.Corner(position, Math.clamp(uv.x, 0, 1), Math.clamp(uv.y, 0, 1));
        }
    }
}
