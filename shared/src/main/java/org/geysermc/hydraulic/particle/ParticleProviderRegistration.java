package org.geysermc.hydraulic.particle;

import org.geysermc.conduit.Value;

/**
 * A particle provider registration seen while scanning a mod.
 *
 * @param type the type of particle that the provider is for, as passed to the registration
 * @param provider the provider, or what makes one from the particle's textures
 */
public record ParticleProviderRegistration(Value type, Value provider) {
}
