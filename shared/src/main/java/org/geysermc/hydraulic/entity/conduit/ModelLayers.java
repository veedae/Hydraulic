package org.geysermc.hydraulic.entity.conduit;

import org.geysermc.conduit.CaptureChannel;
import org.geysermc.conduit.Intercept;
import org.geysermc.conduit.Trace;

import java.util.function.Supplier;

// Vanilla has no method to register a layer with, so only registrations found by Registrations get here
@Intercept("net.minecraft.client.model.geom.ModelLayers")
public class ModelLayers {
    @Intercept.Capture
    public static CaptureChannel<ModelLayerRegistration> CAPTURE;

    public static void register(ModelLayerLocation location, Supplier<Trace> definition) {
        CAPTURE.emit(new ModelLayerRegistration(location, definition));
    }
}
