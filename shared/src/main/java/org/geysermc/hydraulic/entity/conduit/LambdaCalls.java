package org.geysermc.hydraulic.entity.conduit;

import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.geysermc.conduit.asm.Opaque;
import org.geysermc.conduit.asm.Summarizer;
import org.geysermc.hydraulic.entity.animation.Values;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Follows calls to the methods of an interface that is implemented with a lambda. Libraries let mods create what they
 * name things with that way, such as {@code ModelLayerFactory.from("example").registerModelLayer("critter")}.
 */
public final class LambdaCalls {
    private static final String STATIC_INITIALIZER = "<clinit>";

    private LambdaCalls() {
    }

    /**
     * Works out what such a call returns.
     *
     * @param value the call, or a static field that holds what it returned
     * @param context the mod the value was found in
     * @return what the call returns, or null if the value isn't such a call or it can't be followed
     */
    @Nullable
    public static Value follow(@NotNull Value value, @NotNull ConduitContext context) {
        if (value instanceof Value.Field(String owner, String name)) {
            Summary initializer = summarize(context, owner, STATIC_INITIALIZER, List.of());
            value = initializer == null ? null : initializer.assigned(null, name);
        }

        if (!(value instanceof Value.InstanceCall(String owner, String name, Value.Lambda lambda, List<Value> args))) {
            return null;
        }

        Summary method = summarize(context, owner, name, args);
        if (method == null || method.returned() == null) {
            return null;
        }

        // The method can only get what the lambda holds by calling it
        Summary held = summarize(context, lambda.implOwner(), lambda.implMethod(), lambda.captures());
        return held == null || held.returned() == null ? method.returned() : Values.map(method.returned(), part ->
                part instanceof Value.InstanceCall(String _, String _, Value.This _, List<Value> given) && given.isEmpty() ? held.returned() : part);
    }

    private static Summary summarize(ConduitContext context, String owner, String name, List<Value> args) {
        return new Summarizer(context.classLoader(), Opaque.NONE).summarize(owner, name, null, args);
    }
}
