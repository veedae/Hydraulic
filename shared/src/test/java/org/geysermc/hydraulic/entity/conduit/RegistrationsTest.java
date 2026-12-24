package org.geysermc.hydraulic.entity.conduit;

import org.geysermc.conduit.Value;
import org.geysermc.conduit.asm.CallScanner;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class RegistrationsTest {
    private static final Value REGISTRY = new Value.Parameter(0);
    private static final Value TYPE = new Value.Field("example/Entities", "BEAR");
    private static final Value PROVIDER = new Value.Parameter(1);

    @Test
    void methodsOfLibrariesRegisterRenderers() {
        String descriptor = "(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/client/renderer/entity/EntityRendererProvider;)V";
        CallScanner.CallMatch call = Registrations.unify(new CallScanner.CallMatch("example/Library", "addRenderer", descriptor, List.of(REGISTRY, TYPE, PROVIDER)));

        assertEquals("net/minecraft/client/renderer/entity/EntityRenderers", call.owner());
        assertEquals("register", call.name());
        assertEquals(List.of(TYPE, PROVIDER), call.args());
    }

    @Test
    void otherCallsStayTheSame() {
        CallScanner.CallMatch call = new CallScanner.CallMatch("java/util/function/BiConsumer", "accept", "(Ljava/lang/Object;Ljava/lang/Object;)V", List.of(REGISTRY, TYPE, PROVIDER));
        assertSame(call, Registrations.unify(call));
    }

    @Test
    void namesOfLayersAreFoundInAnyFactory() {
        Value factory = new Value.StaticCall("example/Layers", "from", List.of(Value.literal("example")));
        Value location = new Value.InstanceCall("example/Layers", "layer", factory, List.of(Value.literal("bear")));
        assertEquals("new ModelLayerLocation(Identifier.fromNamespaceAndPath(\"example\", \"bear\"), \"main\")", Registrations.layerLocation(location).toString());
    }

    @Test
    void readableLocationsStayTheSame() {
        Value model = new Value.StaticCall("net/minecraft/resources/Identifier", "parse", List.of(Value.literal("example:bear")));
        Value location = new Value.Constructed("net/minecraft/client/model/geom/ModelLayerLocation", List.of(model, Value.literal("main")));
        assertSame(location, Registrations.layerLocation(location));
    }
}
