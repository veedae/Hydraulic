package org.geysermc.hydraulic.block;

import org.geysermc.hydraulic.util.RotationUtil;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementRotation;
import team.unnamed.creative.model.Model;

/**
 * Makes models fit in the space a block can take up on Bedrock, which doesn't show blocks that are bigger.
 */
public final class ModelSize {
    // Bedrock allows 30 pixels, leave some space for rounding
    private static final float MAX_SIZE = 29.9f;
    private static final Vector3f BLOCK_CENTER = new Vector3f(8);

    private ModelSize() {
    }

    /**
     * Squeezes a model on the axes where it is too big.
     *
     * @param model the stitched model
     * @return the squeezed model, or the same model if it fits
     */
    @NotNull
    public static Model fit(@NotNull Model model) {
        Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
        Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);
        for (Element element : model.elements()) {
            Box box = Box.of(element);
            min.min(box.center.sub(box.reach(), new Vector3f()));
            max.max(box.center.add(box.reach(), new Vector3f()));
        }

        Vector3f scale = new Vector3f(MAX_SIZE).div(max.sub(min)).min(new Vector3f(1));
        if (scale.equals(1, 1, 1)) {
            return model;
        }
        return model.toBuilder().elements(model.elements().stream().map(element -> Box.of(element).scale(scale).apply(element)).toList()).build();
    }

    /**
     * Where an element is after it's tilted.
     *
     * @param center the center
     * @param halfSize the distance from the center to each side
     * @param axes the directions of the sides
     */
    private record Box(Vector3f center, Vector3f halfSize, Matrix3f axes) {
        private static Box of(Element element) {
            Vector3f halfSize = vector(element.to()).sub(vector(element.from())).div(2);
            Vector3f center = vector(element.from()).add(halfSize);
            ElementRotation tilt = element.rotation();
            if (tilt == null) {
                return new Box(center, halfSize, new Matrix3f());
            }

            Matrix3f axes = RotationUtil.matrix(tilt.rotation());
            Vector3f origin = vector(tilt.origin());
            return new Box(axes.transform(center.sub(origin)).add(origin), halfSize, axes);
        }

        /**
         * Gets how far the corners are from the center.
         */
        private Vector3f reach() {
            // The size of boxes that are inside out is negative
            Vector3f size = this.halfSize.absolute(new Vector3f());
            return this.axes.getColumn(0, new Vector3f()).absolute().mul(size.x)
                    .add(this.axes.getColumn(1, new Vector3f()).absolute().mul(size.y))
                    .add(this.axes.getColumn(2, new Vector3f()).absolute().mul(size.z));
        }

        private Box scale(Vector3f scale) {
            Vector3f x = this.axes.getColumn(0, new Vector3f()).mul(scale);
            Vector3f y = this.axes.getColumn(1, new Vector3f()).mul(scale);
            Vector3f z = this.axes.getColumn(2, new Vector3f()).mul(scale);
            Vector3f size = new Vector3f(x.length(), y.length(), z.length()).mul(this.halfSize);

            // Squeezing can skew a tilted box, but the sides of an element always have right angles
            z.normalize();
            z.cross(x, y).normalize();
            y.cross(z, x);
            return new Box(this.center.sub(BLOCK_CENTER, new Vector3f()).mul(scale).add(BLOCK_CENTER), size, new Matrix3f(x, y, z));
        }

        private Element apply(Element element) {
            Vector3Float angles = RotationUtil.angles(this.axes);
            return element.toBuilder()
                    .from(vector(this.center.sub(this.halfSize, new Vector3f())))
                    .to(vector(this.center.add(this.halfSize, new Vector3f())))
                    .rotation(angles.equals(Vector3Float.ZERO) ? null : new ElementRotation(vector(this.center), angles, false))
                    .build();
        }

        private static Vector3f vector(Vector3Float vector) {
            return new Vector3f(vector.x(), vector.y(), vector.z());
        }

        private static Vector3Float vector(Vector3f vector) {
            return new Vector3Float(vector.x, vector.y, vector.z);
        }
    }
}
