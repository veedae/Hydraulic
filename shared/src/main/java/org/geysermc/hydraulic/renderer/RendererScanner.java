package org.geysermc.hydraulic.renderer;

import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.Conduits;
import org.geysermc.conduit.Value;
import org.geysermc.conduit.asm.CallScanner;
import org.geysermc.hydraulic.entity.conduit.ModelLayerLocation;
import org.geysermc.hydraulic.entity.conduit.ModelLayerRegistration;
import org.jetbrains.annotations.NotNull;
import org.objectweb.asm.Type;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds what a mod registers to draw its blocks with. Platforms and libraries all have methods of their own for that,
 * so this looks for any that takes the right things instead.
 */
final class RendererScanner {
    private static final String CONSTRUCTOR = "<init>";
    private static final String LAYER_LOCATION = "net/minecraft/client/model/geom/ModelLayerLocation";
    private static final String RENDERER_PROVIDER = "net/minecraft/client/renderer/blockentity/BlockEntityRendererProvider";

    private final List<ModelLayerRegistration> layers = new ArrayList<>();
    private final List<Renderer> renderers = new ArrayList<>();

    /**
     * Scans a mod.
     *
     * @param conduit the mod to scan
     */
    RendererScanner(@NotNull ConduitContext conduit) {
        new CallScanner(conduit.classLoader(), (_, name, descriptor) -> isLayer(name, descriptor) || isRenderer(name, descriptor), call -> {
            // What the method is called on comes before its parameters
            Value first = call.args().get(call.args().size() - 2);
            Value second = call.args().getLast();
            if (isRenderer(call.name(), call.descriptor())) {
                this.renderers.add(new Renderer(first, second));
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

    private static boolean isRenderer(String name, String descriptor) {
        return descriptor.endsWith(";L" + RENDERER_PROVIDER + ";)V") && registers(name, descriptor);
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
    List<ModelLayerRegistration> layers() {
        return this.layers;
    }

    /**
     * Gets the renderers that are registered.
     *
     * @return the registrations, in order
     */
    @NotNull
    List<Renderer> renderers() {
        return this.renderers;
    }

    /**
     * A renderer that is registered.
     *
     * @param type the type of the block entities, or something that holds it
     * @param provider what makes the renderer
     */
    record Renderer(@NotNull Value type, @NotNull Value provider) {
    }
}
