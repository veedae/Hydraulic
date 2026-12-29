package org.geysermc.hydraulic.entity;

import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.entity.animation.Values;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * What a renderer does, including what it inherits from vanilla's renderers.
 *
 * @param rendererClass the internal name of the renderer's class
 * @param constructor the constructor it is created with, or null if it can't be read
 * @param extract its {@code extractRenderState}, or null if it can't be read
 * @param submit its {@code submit}, or null if it draws its entity the way all living entities are
 * @param model the model it draws its entity with, or null if it isn't known
 * @param texture the location of the texture it draws its entity with, or null if it isn't known
 * @param itemScale how large it draws an item, where one is the size of a snowball, or null if it doesn't draw one
 * @param living whether it draws a living entity
 * @param pose the transforms it applies before drawing the model, or null if they aren't known
 */
record RendererSummary(@NotNull String rendererClass, @Nullable Summary constructor, @Nullable Summary extract, @Nullable Summary submit,
                       @Nullable Value model, @Nullable Value texture, @Nullable Float itemScale,
                       boolean living, @Nullable List<PoseStep> pose) {
    // What every renderer draws, whatever the entity looks like
    private static final Set<String> SHARED = Set.of("submitLeash", "submitNameTag");
    private static final Value COLLECTOR = new Value.Parameter(2);

    /**
     * Gets everything the renderer's model may be created in, most likely first.
     *
     * @return the values
     */
    @NotNull
    List<Value> modelSources() {
        List<Value> sources = new ArrayList<>();
        if (this.model != null) {
            sources.add(this.model);
        }

        if (this.constructor != null) {
            this.constructor.invocations().forEach(invocation -> sources.add(invocation.call()));
            this.constructor.assignments().forEach(assignment -> sources.add(assignment.value()));
        }

        return sources;
    }

    /**
     * Checks whether the renderer leaves its entity invisible.
     *
     * @return whether it does, which is false if it isn't known
     */
    boolean drawsNothing() {
        return this.submit != null && this.submit.invocations().stream()
                .map(Summary.Invocation::call)
                .filter(call -> !(call instanceof Value.InstanceCall instance && SHARED.contains(instance.methodName())))
                .noneMatch(call -> Values.contains(call, COLLECTOR::equals));
    }
}
