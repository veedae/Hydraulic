package org.geysermc.hydraulic.particle;

import org.geysermc.conduit.CaptureChannel;
import org.geysermc.conduit.Intercept;
import org.geysermc.conduit.Value;

/**
 * GlitchCore's own event for registering particle providers, which can't be followed to the platform's as it is sent
 * to every listener.
 */
@Intercept("glitchcore.event.client.RegisterParticleSpritesEvent")
public class GlitchCoreParticleEvent {

    @Intercept.Capture
    public static CaptureChannel<ParticleProviderRegistration> CAPTURE;

    public static void registerSpriteSet(Value event, Value type, Value provider) {
        CAPTURE.emit(new ParticleProviderRegistration(type, provider));
    }
}
