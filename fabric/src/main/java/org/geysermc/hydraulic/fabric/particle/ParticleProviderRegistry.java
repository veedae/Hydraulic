package org.geysermc.hydraulic.fabric.particle;

import org.geysermc.conduit.CaptureChannel;
import org.geysermc.conduit.Intercept;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.particle.ParticleProviderRegistration;

@Intercept("net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry")
public class ParticleProviderRegistry {

    @Intercept.Capture
    public static CaptureChannel<ParticleProviderRegistration> CAPTURE;

    public static void register(Value registry, Value type, Value provider) {
        CAPTURE.emit(new ParticleProviderRegistration(type, provider));
    }
}
