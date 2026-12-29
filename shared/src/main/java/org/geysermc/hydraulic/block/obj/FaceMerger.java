package org.geysermc.hydraulic.block.obj;

import org.geysermc.hydraulic.renderer.DrawnCube;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Puts the triangles that faces were split into back together, as most of them are rectangles that way.
 */
final class FaceMerger {
    private static final float MAX_DISTANCE = 1.0E-4f;
    private static final float MAX_BEND = 1.0E-3f;

    private FaceMerger() {
    }

    /**
     * Merges triangles with whatever they are part of.
     *
     * @param faces the faces
     * @return the merged faces
     */
    @NotNull
    static List<ObjFile.Face> merge(@NotNull List<ObjFile.Face> faces) {
        List<ObjFile.Face> merged = new ArrayList<>();
        List<ObjFile.Face> triangles = new ArrayList<>();
        faces.forEach(face -> (face.corners().size() == 3 ? triangles : merged).add(face));

        while (!triangles.isEmpty()) {
            ObjFile.Face face = triangles.removeFirst();
            for (int i = 0; i < triangles.size(); i++) {
                ObjFile.Face joined = join(face, triangles.get(i));
                if (joined != null) {
                    face = joined;
                    triangles.remove(i);
                    i = -1; // Ones that didn't fit before can fit now
                }
            }
            merged.add(face);
        }
        return merged;
    }

    /**
     * Joins a triangle to a face if they share an edge and have nothing between them that would show.
     */
    @Nullable
    private static ObjFile.Face join(ObjFile.Face face, ObjFile.Face triangle) {
        if (!face.material().equals(triangle.material()) || normal(face.corners()).dot(normal(triangle.corners())) < 1 - MAX_BEND) {
            return null;
        }

        List<DrawnCube.Corner> corners = face.corners();
        for (int i = 0; i < corners.size(); i++) {
            DrawnCube.Corner start = corners.get(i);
            DrawnCube.Corner end = corners.get((i + 1) % corners.size());
            for (int j = 0; j < 3; j++) {
                if (isSame(start, triangle.corners().get((j + 1) % 3)) && isSame(end, triangle.corners().get(j))) {
                    List<DrawnCube.Corner> joined = new ArrayList<>(corners);
                    joined.add(i + 1, triangle.corners().get((j + 2) % 3));
                    return simplify(face.material(), joined);
                }
            }
        }
        return null;
    }

    private static boolean isSame(DrawnCube.Corner first, DrawnCube.Corner second) {
        return first.position().equals(second.position(), MAX_DISTANCE)
                && Math.abs(first.u() - second.u()) < MAX_DISTANCE && Math.abs(first.v() - second.v()) < MAX_DISTANCE;
    }

    /**
     * Removes corners that are in the middle of an edge.
     *
     * @return the face, or null if it has a dent
     */
    @Nullable
    private static ObjFile.Face simplify(ObjFile.Material material, List<DrawnCube.Corner> corners) {
        Vector3f normal = normal(corners);
        List<DrawnCube.Corner> needed = new ArrayList<>();
        for (int i = 0; i < corners.size(); i++) {
            Vector3f corner = corners.get(i).position();
            Vector3f before = corner.sub(corners.get((i + corners.size() - 1) % corners.size()).position(), new Vector3f()).normalize();
            Vector3f after = corners.get((i + 1) % corners.size()).position().sub(corner, new Vector3f()).normalize();
            float turn = before.cross(after).dot(normal);
            if (turn < -MAX_BEND) {
                return null;
            } else if (turn > MAX_BEND) {
                needed.add(corners.get(i));
            }
        }
        return needed.size() < 3 ? null : new ObjFile.Face(material, needed);
    }

    private static Vector3f normal(List<DrawnCube.Corner> corners) {
        // Adds up the triangles of the face, so corners in a straight line don't matter
        Vector3f normal = new Vector3f();
        Vector3f start = corners.getFirst().position();
        for (int i = 1; i < corners.size() - 1; i++) {
            Vector3f first = corners.get(i).position().sub(start, new Vector3f());
            normal.add(first.cross(corners.get(i + 1).position().sub(start, new Vector3f())));
        }
        return normal.normalize();
    }
}
