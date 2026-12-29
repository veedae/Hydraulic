package org.geysermc.hydraulic.entity;

import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What a renderer does, including what it inherits from vanilla's renderers.
 *
 * @param rendererClass the internal name of the renderer's class
 * @param constructor the constructor it is created with, or null if it can't be read
 * @param extract its {@code extractRenderState}, or null if it can't be read
 * @param submit its {@code submit}, or null if it draws its entity the way all living entities are
 * @param model the model it draws its entity with, or null if it isn't known
 * @param texture the location of the texture it draws its entity with, or null if it isn't known
 */
record RendererSummary(@NotNull String rendererClass, @Nullable Summary constructor, @Nullable Summary extract, @Nullable Summary submit,
                       @Nullable Value model, @Nullable Value texture) {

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
}
