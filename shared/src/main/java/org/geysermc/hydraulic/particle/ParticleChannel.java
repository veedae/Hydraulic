package org.geysermc.hydraulic.particle;

import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * Something about a particle that changes during its lifetime. Each is a curve on Bedrock, whose points are sent along
 * with the particle.
 */
enum ParticleChannel {
    X(0),
    Y(0),
    Z(0),
    SIZE(0),
    ROTATION(0),
    TEXTURE(0),
    RED(1),
    GREEN(1),
    BLUE(1),
    ALPHA(1);

    /**
     * How many points each curve has, spread evenly over the lifetime.
     */
    static final int POINTS = 10;

    private final float defaultValue;

    ParticleChannel(float defaultValue) {
        this.defaultValue = defaultValue;
    }

    /**
     * Gets what a point is when it isn't sent.
     *
     * @return the value
     */
    float defaultValue() {
        return this.defaultValue;
    }

    /**
     * Gets the Molang variable with the current value.
     *
     * @return the name of the variable
     */
    @NotNull
    String variable() {
        return "variable." + this.name().toLowerCase(Locale.ROOT);
    }

    /**
     * Gets the Molang variable with one of the points of the curve.
     *
     * @param point the index of the point
     * @return the name of the variable
     */
    @NotNull
    String variable(int point) {
        return this.variable() + "_" + point;
    }
}
