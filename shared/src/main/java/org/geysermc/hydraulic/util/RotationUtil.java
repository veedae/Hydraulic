package org.geysermc.hydraulic.util;

import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3f;
import org.joml.Matrix3fc;
import team.unnamed.creative.base.Vector3Float;

/**
 * Works with the angles of model elements, which Java applies on X first, then on Y and then on Z.
 */
public final class RotationUtil {
    private static final double QUARTER_TURN = Math.toRadians(90);

    private RotationUtil() {
    }

    /**
     * Gets the angles of a rotation.
     *
     * @param rotation the rotation
     * @return the angles in degrees
     */
    @NotNull
    public static Vector3Float angles(@NotNull Matrix3fc rotation) {
        double sinY = -rotation.m02();
        if (Math.abs(sinY) > 0.9999) {
            // X and Z rotate around the same axis when Y is a quarter turn, so only one of them is needed
            return degrees(Math.atan2(-rotation.m21(), rotation.m11()), Math.copySign(QUARTER_TURN, sinY), 0);
        }
        return degrees(Math.atan2(rotation.m12(), rotation.m22()), Math.asin(sinY), Math.atan2(rotation.m01(), rotation.m00()));
    }

    /**
     * Gets the rotation that angles stand for.
     *
     * @param angles the angles in degrees
     * @return the rotation
     */
    @NotNull
    public static Matrix3f matrix(@NotNull Vector3Float angles) {
        return new Matrix3f().rotationZYX(
                (float) Math.toRadians(angles.z()), (float) Math.toRadians(angles.y()), (float) Math.toRadians(angles.x())
        );
    }

    /**
     * Gets the angles something has after rotating it together with the block it is part of.
     *
     * @param angles the angles in degrees
     * @param xTurns the quarter turns of the block on X, as in a block state
     * @param yTurns the quarter turns of the block on Y, as in a block state
     * @return the new angles in degrees
     */
    @NotNull
    public static Vector3Float turn(@NotNull Vector3Float angles, int xTurns, int yTurns) {
        Matrix3f turn = new Matrix3f()
                .rotateY((float) (-yTurns * QUARTER_TURN))
                .rotateX((float) (-xTurns * QUARTER_TURN));
        return angles(turn.mul(matrix(angles), new Matrix3f()).mul(turn.transpose()));
    }

    private static Vector3Float degrees(double x, double y, double z) {
        return new Vector3Float(degrees(x), degrees(y), degrees(z));
    }

    private static float degrees(double radians) {
        return Math.round(Math.toDegrees(radians) * 1000) / 1000f;
    }
}
