package org.geysermc.hydraulic.entity;

import net.minecraft.resources.Identifier;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.entity.animation.AnimationCompiler.CompiledAnimation;
import org.geysermc.hydraulic.entity.animation.ModelBinding;
import org.geysermc.hydraulic.entity.animation.StateProperty;
import org.geysermc.hydraulic.entity.runtime.ClientCall;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * A modded entity type, with everything its client-side renderer was found to draw it with.
 *
 * @param id the entity type's identifier
 * @param model the geometry it is drawn with
 * @param textures the textures it may be drawn with, one per variant, possibly empty
 * @param binding the model class and layer its renderer uses, or null if it could not be found
 * @param animation the animation its model's code was compiled to, or null if there is none
 * @param baby what its babies are drawn with, or null if it's the same as for adults
 * @param texture computes which of the textures the entity is drawn with, from the entity, or null if
 *                that isn't known
 * @param clientCalls calls the entity only makes on the client that its animations depend on
 */
public record CustomEntity(@NotNull Identifier id, @NotNull JavaEntityModel model, @NotNull List<String> textures,
                           @Nullable ModelBinding binding, @Nullable CompiledAnimation animation, @Nullable Baby baby, @Nullable Value texture,
                           @NotNull List<ClientCall> clientCalls
) {
    /**
     * Gets every geometry the entity type is drawn with.
     *
     * @return the models
     */
    @NotNull
    public List<JavaEntityModel> models() {
        return this.baby == null ? List.of(this.model) : List.of(this.model, this.baby.model());
    }

    /**
     * Gets the entity properties its animations read.
     *
     * @return the properties
     */
    @NotNull
    public List<StateProperty> properties() {
        return Stream.of(this.animation, this.baby == null ? null : this.baby.animation())
                .filter(Objects::nonNull)
                .flatMap(animation -> animation.properties().stream())
                .distinct()
                .toList();
    }

    /**
     * What babies are drawn with.
     *
     * @param model the geometry they are drawn with
     * @param animation the animation its model's code was compiled to, or null if there is none
     */
    public record Baby(@NotNull JavaEntityModel model, @Nullable CompiledAnimation animation) {
    }
}
