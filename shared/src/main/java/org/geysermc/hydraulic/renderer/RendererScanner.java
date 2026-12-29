package org.geysermc.hydraulic.renderer;

import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.Conduits;
import org.geysermc.conduit.Value;
import org.geysermc.conduit.asm.CallScanner;
import org.geysermc.hydraulic.entity.conduit.EntityTypeBuild;
import org.geysermc.hydraulic.entity.conduit.ModelLayerLocation;
import org.geysermc.hydraulic.entity.conduit.ModelLayerRegistration;
import org.geysermc.hydraulic.entity.conduit.ResourceKey;
import org.jetbrains.annotations.NotNull;
import org.objectweb.asm.Type;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds what a mod registers to draw its blocks or entities with. Platforms and libraries all have methods of their own for that,
 * so this looks for any that takes the right things instead.
 */
public final class RendererScanner {
    private static final String CONSTRUCTOR = "<init>";
    private static final String ENTITY_TYPE_BUILDER = "net/minecraft/world/entity/EntityType$Builder";
    private static final String BUILD = "build";
    private static final String LAYER_LOCATION = "net/minecraft/client/model/geom/ModelLayerLocation";

    private final String provider;
    private final List<ModelLayerRegistration> layers = new ArrayList<>();
    private final List<Renderer> renderers = new ArrayList<>();
    private final List<EntityTypeBuild> entityTypes = new ArrayList<>();

    /**
     * Scans a mod.
     *
     * @param conduit the mod to scan
     * @param provider the internal name of what makes the renderers to look for
     */
    public RendererScanner(@NotNull ConduitContext conduit, @NotNull String provider) {
        this.provider = provider;
        new CallScanner(conduit.classLoader(), (owner, name, descriptor) ->
                isLayer(name, descriptor) || this.isRenderer(name, descriptor) || isEntityType(owner, name), call -> {
            // What the method is called on comes before its parameters
            Value first = call.args().get(call.args().size() - 2);
            Value second = call.args().getLast();
            if (this.isRenderer(call.name(), call.descriptor())) {
                this.renderers.add(new Renderer(first, second));
                return;
            } else if (isEntityType(call.owner(), call.name())) {
                this.entityTypes.add(new EntityTypeBuild(first, Conduits.as(second, ResourceKey.class, conduit)));
                return;
            }

            ModelLayerLocation location = Conduits.as(first, ModelLayerLocation.class, conduit);
            if (location != null && location.layer() != null && location.model() != null
                    && location.model().namespace() != null && location.model().path() != null) {
                this.layers.add(new ModelLayerRegistration(location, second));
            }
        }).scanAll();
    }

    private static boolean isLayer(String name, String descriptor) {
        return descriptor.startsWith("(L" + LAYER_LOCATION + ";L") && !descriptor.contains(";L" + LAYER_LOCATION) && registers(name, descriptor);
    }

    private boolean isRenderer(String name, String descriptor) {
        return descriptor.endsWith(";L" + this.provider + ";)V") && registers(name, descriptor);
    }

    private static boolean isEntityType(String owner, String name) {
        return owner.equals(ENTITY_TYPE_BUILDER) && name.equals(BUILD);
    }

    private static boolean registers(String name, String descriptor) {
        return !name.equals(CONSTRUCTOR) && Type.getReturnType(descriptor) == Type.VOID_TYPE && Type.getArgumentCount(descriptor) == 2;
    }

    /**
     * Gets the models that are registered.
     *
     * @return the registrations, in order
     */
    @NotNull
    public List<ModelLayerRegistration> layers() {
        return this.layers;
    }

    /**
     * Gets the renderers that are registered.
     *
     * @return the registrations, in order
     */
    @NotNull
    public List<Renderer> renderers() {
        return this.renderers;
    }

    /**
     * Gets the entity types that are built.
     *
     * @return the entity types, in order
     */
    @NotNull
    public List<EntityTypeBuild> entityTypes() {
        return this.entityTypes;
    }

    /**
     * A renderer that is registered.
     *
     * @param type the type of what is drawn, or something that holds it
     * @param provider what makes the renderer
     */
    public record Renderer(@NotNull Value type, @NotNull Value provider) {
    }
}
