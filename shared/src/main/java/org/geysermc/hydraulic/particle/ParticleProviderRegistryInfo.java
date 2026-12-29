package org.geysermc.hydraulic.particle;

import org.geysermc.conduit.CaptureChannel;
import org.jetbrains.annotations.NotNull;

import java.util.function.Supplier;

/**
 * The platform's particle provider registry, and the channel its registrations are captured on.
 *
 * @param registryClass the class that contains the registration method
 * @param captureChannel the capture channel that will be used to capture the registration
 */
public record ParticleProviderRegistryInfo(@NotNull Class<?> registryClass,
                                           @NotNull Supplier<CaptureChannel<ParticleProviderRegistration>> captureChannel
) {
}
