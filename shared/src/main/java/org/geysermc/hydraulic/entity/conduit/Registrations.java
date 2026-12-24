package org.geysermc.hydraulic.entity.conduit;

import org.geysermc.conduit.Value;
import org.geysermc.conduit.asm.CallScanner;
import org.geysermc.hydraulic.entity.animation.Values;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Finds renderers and model layers by what the method that registers them takes. Many mods don't use the platform's method,
 * but the one of a library or their own.
 */
public final class Registrations {
    private static final String REGISTER = "register";
    private static final String RENDERERS = "net/minecraft/client/renderer/entity/EntityRenderers";
    private static final String LAYERS = "net/minecraft/client/model/geom/ModelLayers";
    private static final String LAYER_LOCATION = "net/minecraft/client/model/geom/ModelLayerLocation";
    private static final String IDENTIFIER = "net/minecraft/resources/Identifier";
    private static final String DEFAULT_LAYER = "main";
    private static final Pattern RENDERER = Pattern.compile(
            "\\(L(net/minecraft/world/entity/EntityType|java/util/function/Supplier);Lnet/minecraft/client/renderer/entity/EntityRendererProvider;\\).*");
    private static final Pattern LAYER = Pattern.compile("\\(L" + LAYER_LOCATION + ";L[^;]*(Supplier|Provider);\\).*");

    private Registrations() {
    }

    /**
     * Checks if a method can register a renderer or a model layer.
     *
     * @param owner the class of the method
     * @param descriptor the descriptor of the method
     * @return whether it can
     */
    public static boolean matches(@NotNull String owner, @NotNull String descriptor) {
        return RENDERER.matcher(descriptor).matches() || LAYER.matcher(descriptor).matches() || owner.equals("java/util/function/BiConsumer");
    }

    /**
     * Turns the call of a method that registers something into the call that is captured.
     *
     * @param call the call
     * @return the same call if it doesn't register anything
     */
    @NotNull
    public static CallScanner.CallMatch unify(@NotNull CallScanner.CallMatch call) {
        if (call.args().size() < 2) {
            return call;
        }

        // The first argument of a method that isn't static is its object
        List<Value> args = call.args().subList(call.args().size() - 2, call.args().size());
        if (RENDERER.matcher(call.descriptor()).matches()) {
            return new CallScanner.CallMatch(RENDERERS, REGISTER, call.descriptor(), args);
        }
        if (LAYER.matcher(call.descriptor()).matches() || args.getFirst() instanceof Value.Constructed(String type, List<Value> _) && type.equals(LAYER_LOCATION)) {
            return new CallScanner.CallMatch(LAYERS, REGISTER, call.descriptor(), List.of(layerLocation(args.getFirst()), args.getLast()));
        }
        return call;
    }

    /**
     * Makes the location of a model layer readable. However a mod creates one, it has to give the namespace, the path and maybe the layer.
     *
     * @param location the location
     * @return the same location if it is readable already
     */
    @NotNull
    public static Value layerLocation(@NotNull Value location) {
        List<String> names = Values.texts(location);
        if (names.size() < 2 || Values.contains(location, value -> value instanceof Value.StaticCall call && call.className().equals(IDENTIFIER))) {
            return location;
        }

        Value model = new Value.StaticCall(IDENTIFIER, "fromNamespaceAndPath", List.of(Value.literal(names.get(0)), Value.literal(names.get(1))));
        return new Value.Constructed(LAYER_LOCATION, List.of(model, Value.literal(names.size() > 2 ? names.get(2) : DEFAULT_LAYER)));
    }
}
