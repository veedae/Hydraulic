package org.geysermc.hydraulic.neoforge.particle;

import org.geysermc.conduit.CaptureChannel;
import org.geysermc.conduit.Intercept;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.particle.ParticleProviderRegistration;

@Intercept("net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent")
public class RegisterParticleProviders {

    @Intercept.Capture
    public static CaptureChannel<ParticleProviderRegistration> CAPTURE;

    public static void registerSpecial(Value event, Value type, Value provider) {
        CAPTURE.emit(new ParticleProviderRegistration(type, provider));
    }

    public static void registerSpriteSet(Value event, Value type, Value provider) {
        CAPTURE.emit(new ParticleProviderRegistration(type, provider));
    }
}
