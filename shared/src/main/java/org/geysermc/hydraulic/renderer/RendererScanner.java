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
import java.util.Arrays;
import java.util.List;

/**
 * Finds what a mod registers to draw its blocks or entities with. Platforms and libraries all have methods of their own for that,
 * so this looks for any that takes the right things instead.
 */
public final class RendererScanner {
    private static final String CONSTRUCTOR = "<init>";
    private static final String ENTITY_TYPE_BUILDER = "net/minecraft/world/entity/EntityType$Builder";
    private static final String BUILD = "build";
    private static final String REGISTER = "register";
    private static final String FLUID_MODEL = "net/minecraft/client/renderer/block/FluidModel$Unbaked";
    private static final String SKULL_TYPE = "net/minecraft/world/level/block/SkullBlock$Type";
    private static final String LAYER_LOCATION = "net/minecraft/client/model/geom/ModelLayerLocation";

    private final String provider;
    private final List<ModelLayerRegistration> layers = new ArrayList<>();
    private final List<Renderer> renderers = new ArrayList<>();
    private final List<FluidModel> fluidModels = new ArrayList<>();
    private final List<SkullModel> skullModels = new ArrayList<>();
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
                isLayer(name, descriptor) || this.isRenderer(name, descriptor) || isFluidModel(name, descriptor) || isSkullModel(name, descriptor)
                        || isEntityType(owner, name), call -> {
            if (isFluidModel(call.name(), call.descriptor())) {
                this.fluidModels.add(fluidModel(call.descriptor(), call.args()));
                return;
            } else if (isSkullModel(call.name(), call.descriptor())) {
                int count = call.args().size();
                this.skullModels.add(new SkullModel(call.args().get(count - 3), call.args().get(count - 2), call.args().getLast()));
                return;
            }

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

    // Fluids are registered along with their flowing variant, or one by one
    private static boolean isFluidModel(String name, String descriptor) {
        return name.startsWith(REGISTER) && descriptor.contains("L" + FLUID_MODEL + ";") && Type.getReturnType(descriptor) == Type.VOID_TYPE
                && Type.getArgumentCount(descriptor) > 1;
    }

    private static FluidModel fluidModel(String descriptor, List<Value> args) {
        Type[] types = Type.getArgumentTypes(descriptor);
        List<Value> fluids = new ArrayList<>(args.subList(args.size() - types.length, args.size()));
        Value model = fluids.remove(Arrays.asList(types).indexOf(Type.getObjectType(FLUID_MODEL)));
        return new FluidModel(fluids, model);
    }

    // The type comes first, and then the texture and the model in any order
    private static boolean isSkullModel(String name, String descriptor) {
        return name.startsWith(REGISTER) && descriptor.startsWith("(L" + SKULL_TYPE + ";") && Type.getArgumentCount(descriptor) == 3;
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
     * Gets the models of fluids that are registered.
     *
     * @return the registrations, in order
     */
    @NotNull
    public List<FluidModel> fluidModels() {
        return this.fluidModels;
    }

    /**
     * Gets the models of skulls that are registered.
     *
     * @return the registrations, in order
     */
    @NotNull
    public List<SkullModel> skullModels() {
        return this.skullModels;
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
     * A model of a fluid that is registered.
     *
     * @param registeredWith everything it is registered with, which includes the fluids
     * @param model the {@code FluidModel.Unbaked}
     */
    public record FluidModel(@NotNull List<Value> registeredWith, @NotNull Value model) {
    }

    /**
     * A model of a skull that is registered.
     *
     * @param type the {@code SkullBlock.Type}
     * @param first the texture or the model
     * @param second the other one of those
     */
    public record SkullModel(@NotNull Value type, @NotNull Value first, @NotNull Value second) {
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
