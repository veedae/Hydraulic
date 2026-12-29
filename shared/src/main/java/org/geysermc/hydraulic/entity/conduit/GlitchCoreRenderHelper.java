package org.geysermc.hydraulic.entity.conduit;

import org.geysermc.conduit.CaptureChannel;
import org.geysermc.conduit.Intercept;
import org.geysermc.conduit.Trace;
import org.geysermc.conduit.Value;

import java.util.function.Supplier;

/**
 * GlitchCore's own registry, which can't be followed to the platform's as a mixin fills in its methods.
 */
@Intercept("glitchcore.util.RenderHelper")
public class GlitchCoreRenderHelper {

    @Intercept.Capture
    public static CaptureChannel<ModelLayerRegistration> LAYERS;

    @Intercept.Capture
    public static CaptureChannel<EntityRendererRegistration> RENDERERS;

    public static void registerLayerDefinition(ModelLayerLocation location, Value definition) {
        LAYERS.emit(new ModelLayerRegistration(location, definition));
    }

    public static void registerEntityRenderer(Value type, Supplier<Trace> provider) {
        RENDERERS.emit(new EntityRendererRegistration(type, provider));
    }
}
