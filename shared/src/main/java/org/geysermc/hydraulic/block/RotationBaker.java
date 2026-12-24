package org.geysermc.hydraulic.block;

import org.jetbrains.annotations.NotNull;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.Model;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Bakes the rotation of a blockstate variant into its model, textures included.
 * <p>
 * The transformation component can only rotate a whole block, so this is for models that are one part of it.
 * See {@link UvLockBaker} for variants that keep their textures in place.
 */
public final class RotationBaker {
    private RotationBaker() {
    }

    /**
     * Bakes a variant rotation into the elements of a model.
     *
     * @param model the stitched model, with a UV on every face
     * @param x the variant X rotation
     * @param y the variant Y rotation
     * @return the rotated elements
     */
    @NotNull
    static List<Element> bake(@NotNull Model model, int x, int y) {
        int xTurns = Math.floorMod(x / 90, 4);
        int yTurns = Math.floorMod(y / 90, 4);
        return model.elements().stream().map(element -> bake(element, xTurns, yTurns)).toList();
    }

    /**
     * Bakes a variant rotation that also turns on Z, which happens after the others.
     *
     * @param model the stitched model, with a UV on every face
     * @param x the variant X rotation
     * @param y the variant Y rotation
     * @param z the variant Z rotation
     * @return the rotated elements
     */
    @NotNull
    static List<Element> bake(@NotNull Model model, int x, int y, int z) {
        Model turned = model.toBuilder().elements(bake(model, x, y)).build();
        // Turning on Z is the same as lying the model down, turning it on Y and putting it back up
        Model lying = turned.toBuilder().elements(bake(turned, 270, -z)).build();
        return bake(lying, 90, 0);
    }

    private static Element bake(Element element, int xTurns, int yTurns) {
        Map<CubeFace, ElementFace> faces = new EnumMap<>(CubeFace.class);
        element.faces().forEach((direction, face) -> {
            CubeFace rotatedDirection = UvLockBaker.rotate(direction, xTurns, yTurns);
            CubeFace cullFace = face.cullFace() == null ? null : UvLockBaker.rotate(face.cullFace(), xTurns, yTurns);

            Vector3Float top = UvLockBaker.rotate(textureTop(direction), Vector3Float.ZERO, xTurns, yTurns);
            int rotation = (face.rotation() + turn(rotatedDirection, top)) % 360;
            faces.put(rotatedDirection, ElementFace.face(face.uv(), face.texture(), cullFace, rotation, face.tintIndex()));
        });

        return UvLockBaker.rotateBounds(element, xTurns, yTurns).toBuilder().faces(faces).build();
    }

    /**
     * Gets how far a texture has to turn clockwise on a face for its top to point in a direction.
     *
     * @param face the face
     * @param top the direction, along one of the axes of the face
     * @return the rotation in degrees
     */
    public static int turn(@NotNull CubeFace face, @NotNull Vector3Float top) {
        Vector3Float normal = Vector3Float.ZERO.with(face.axis(), face.factor());
        Vector3Float current = textureTop(face);
        int degrees = 0;
        while (current.dot(top) < 0.5f) {
            current = current.crossProduct(normal);
            degrees += 90;
        }
        return degrees;
    }

    /**
     * Gets the direction the top of an unrotated texture points in.
     */
    private static Vector3Float textureTop(CubeFace face) {
        return switch (face) {
            case UP -> new Vector3Float(0, 0, -1);
            case DOWN -> new Vector3Float(0, 0, 1);
            default -> new Vector3Float(0, 1, 0);
        };
    }
}
