package org.geysermc.hydraulic.util;

import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import team.unnamed.creative.base.Vector3Float;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RotationUtilTest {
    @ParameterizedTest
    @CsvSource({ "0, 0, 0", "22.5, 0, 0", "0, -45, 0", "30, 40, 50", "-170, 80, 100", "0, 90, 0", "35, 90, 0", "35, -90, 20" })
    void readsAnglesOnAllAxes(float x, float y, float z) {
        Matrix3f rotation = RotationUtil.matrix(new Vector3Float(x, y, z));
        assertSameRotation(rotation, RotationUtil.matrix(RotationUtil.angles(rotation)));
    }

    @Test
    void turnsASingleAxisWithTheBlock() {
        assertEquals(new Vector3Float(0, 0, -22.5f), RotationUtil.turn(new Vector3Float(-22.5f, 0, 0), 0, 1));
        assertEquals(new Vector3Float(0, 45, 0), RotationUtil.turn(new Vector3Float(0, 45, 0), 0, 3));
    }

    @Test
    void turnsAllAxesWithTheBlock() {
        Vector3Float angles = new Vector3Float(30, 40, 50);
        Matrix3f block = new Matrix3f().rotateY((float) Math.toRadians(-90)).rotateX((float) Math.toRadians(-180));
        Matrix3f expected = block.mul(RotationUtil.matrix(angles), new Matrix3f()).mul(block.transpose(new Matrix3f()));
        assertSameRotation(expected, RotationUtil.matrix(RotationUtil.turn(angles, 2, 1)));
    }

    private static void assertSameRotation(Matrix3f expected, Matrix3f actual) {
        for (Vector3f axis : new Vector3f[] { new Vector3f(1, 0, 0), new Vector3f(0, 1, 0), new Vector3f(0, 0, 1) }) {
            Vector3f expectedAxis = expected.transform(axis, new Vector3f());
            Vector3f actualAxis = actual.transform(axis, new Vector3f());
            assertTrue(expectedAxis.equals(actualAxis, 0.001f), () -> expectedAxis + " is not " + actualAxis);
        }
    }
}
