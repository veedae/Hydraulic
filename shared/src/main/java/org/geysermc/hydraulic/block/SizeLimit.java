package org.geysermc.hydraulic.block;

import org.jetbrains.annotations.NotNull;
import team.unnamed.creative.base.Axis3D;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;

import java.util.List;
import java.util.Map;
import java.util.stream.DoubleStream;
import java.util.stream.Stream;

/**
 * Makes models small enough for Bedrock, which doesn't show blocks that are larger than 30 pixels on an axis or that
 * are completely outside of their own space. Java allows 48 pixels, and mods can go past that.
 */
final class SizeLimit {
    private static final float MAX_SIZE = 30;
    private static final float BLOCK_SIZE = 16;
    private static final float ROUNDING_ERROR = 0.001f;
    private static final int MAX_ATTEMPTS = 5;

    private SizeLimit() {
    }

    /**
     * Squeezes a model on the axes it is too large on. Only doing it on those keeps e.g. wide tracks connected to
     * the next ones.
     *
     * @param elements the prepared elements of the model
     * @return the elements to use, which are the same ones if they fit
     */
    @NotNull
    static List<Element> fit(@NotNull List<Element> elements) {
        if (elements.isEmpty()) {
            return elements;
        }

        List<Element> fitted = reachBlock(elements);
        // Rotated elements can't be squeezed exactly, so they may still be a bit too large afterwards
        for (int i = 0; i < MAX_ATTEMPTS; i++) {
            List<Element> squeezed = squeeze(fitted);
            if (squeezed == fitted) {
                break;
            }
            fitted = squeezed;
        }
        return fitted;
    }

    private static List<Element> squeeze(List<Element> elements) {
        Vector3Float scale = Vector3Float.ONE;
        Vector3Float center = Vector3Float.ZERO;
        for (Axis3D axis : Axis3D.values()) {
            // Blocks can't be taller than the limit either when they start above the ground
            float min = axis == Axis3D.Y ? Math.min(min(elements, axis), 0) : min(elements, axis);
            float max = max(elements, axis);
            if (max - min > MAX_SIZE + ROUNDING_ERROR) {
                // Sides that are in the block's own space stay where they are, so it's still on the ground or against a wall
                float before = Math.max(-min, 0);
                float after = Math.max(max - BLOCK_SIZE, 0);
                scale = scale.with(axis, MAX_SIZE / (max - min));
                center = center.with(axis, BLOCK_SIZE * before / (before + after));
            }
        }

        if (scale.equals(Vector3Float.ONE)) {
            return elements;
        }

        Vector3Float finalScale = scale;
        Vector3Float finalCenter = center;
        return elements.stream().map(element -> ElementBaker.scale(element, finalScale, finalCenter)).toList();
    }

    /**
     * Adds something that can't be seen to models that are next to the block, so they also reach into it.
     */
    private static List<Element> reachBlock(List<Element> elements) {
        Vector3Float corner = Vector3Float.ZERO;
        boolean outside = false;
        for (Axis3D axis : Axis3D.values()) {
            float min = min(elements, axis);
            float max = max(elements, axis);
            outside |= max < 1 || min > BLOCK_SIZE - 1;
            corner = corner.with(axis, Math.clamp((min + max) / 2, 0, BLOCK_SIZE - 1));
        }

        if (!outside) {
            return elements;
        }

        // Faces without a UV are left out of the geometry
        ElementFace face = elements.getFirst().faces().values().iterator().next();
        ElementFace hidden = ElementFace.face(null, face.texture(), null, 0, ElementFace.DEFAULT_TINT_INDEX);
        Element anchor = Element.element().from(corner).to(corner.add(Vector3Float.ONE)).faces(Map.of(CubeFace.UP, hidden)).build();
        return Stream.concat(elements.stream(), Stream.of(anchor)).toList();
    }

    private static float min(List<Element> elements, Axis3D axis) {
        return (float) positions(elements, axis).min().orElseThrow();
    }

    private static float max(List<Element> elements, Axis3D axis) {
        return (float) positions(elements, axis).max().orElseThrow();
    }

    private static DoubleStream positions(List<Element> elements, Axis3D axis) {
        return elements.stream().flatMap(element -> ElementBaker.corners(element).stream()).mapToDouble(corner -> corner.get(axis));
    }
}
