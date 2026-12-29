package org.geysermc.hydraulic.fabric.entity;

import org.geysermc.conduit.CaptureChannel;
import org.geysermc.conduit.Intercept;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.entity.conduit.ModelLayerLocation;
import org.geysermc.hydraulic.entity.conduit.ModelLayerRegistration;

@Intercept("net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry")
public class ModelLayerRegistry {

    @Intercept.Capture
    public static CaptureChannel<ModelLayerRegistration> CAPTURE;

    public static void registerModelLayer(ModelLayerLocation location, Value definition) {
        CAPTURE.emit(new ModelLayerRegistration(location, definition));
    }
}
