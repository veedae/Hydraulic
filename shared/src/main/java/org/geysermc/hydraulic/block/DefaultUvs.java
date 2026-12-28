package org.geysermc.hydraulic.block;

import org.jetbrains.annotations.NotNull;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.texture.TextureUV;

import java.util.EnumMap;
import java.util.Map;

/**
 * Java models can leave out a face's UV (e.g. the vanilla wall and fence templates),
 * in which case it is worked out from the element bounds. Bedrock geometry has no
 * such default, so these faces need their UV set explicitly.
 */
public final class DefaultUvs {
    /**
     * Gets the default UV Java uses for a face of an element.
     *
     * @param face the face
     * @param from the element start, in model units
     * @param to the element end, in model units
     * @return the default UV, in the 0-1 range used by creative
     */
    @NotNull
    public static TextureUV defaultUv(@NotNull CubeFace face, @NotNull Vector3Float from, @NotNull Vector3Float to) {
        Vector3Float f = from.divide(16);
        Vector3Float t = to.divide(16);
        return switch (face) {
            case WEST -> TextureUV.uv(f.z(), 1 - t.y(), t.z(), 1 - f.y());
            case EAST -> TextureUV.uv(1 - t.z(), 1 - t.y(), 1 - f.z(), 1 - f.y());
            case DOWN -> TextureUV.uv(f.x(), 1 - t.z(), t.x(), 1 - f.z());
            case UP -> TextureUV.uv(f.x(), f.z(), t.x(), t.z());
            case NORTH -> TextureUV.uv(1 - t.x(), 1 - t.y(), 1 - f.x(), 1 - f.y());
            case SOUTH -> TextureUV.uv(f.x(), 1 - t.y(), t.x(), 1 - f.y());
        };
    }

    /**
     * Sets the default UV on every face of the element that doesn't have one.
     *
     * @param element the element
     * @return the element with a UV on every face
     */
    @NotNull
    public static Element fill(@NotNull Element element) {
        Map<CubeFace, ElementFace> faces = new EnumMap<>(CubeFace.class);
        element.faces().forEach((direction, face) -> {
            TextureUV uv = face.uv() != null ? face.uv() : defaultUv(direction, element.from(), element.to());
            faces.put(direction, ElementFace.face(uv, face.texture(), face.cullFace(), face.rotation(), face.tintIndex()));
        });

        return element.toBuilder().faces(faces).build();
    }
}
