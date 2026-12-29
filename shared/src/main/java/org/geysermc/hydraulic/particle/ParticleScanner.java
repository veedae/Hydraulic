package org.geysermc.hydraulic.particle;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.Value;
import org.geysermc.conduit.VirtualMachine;
import org.geysermc.conduit.VirtualMachineFactory;
import org.geysermc.hydraulic.util.RegistryUtil;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Scans a mod's jars for the providers it registers for its particles.
 */
final class ParticleScanner {
    private ParticleScanner() {
    }

    /**
     * Runs the scan.
     *
     * @param context the mod to scan
     * @param registry the platform's particle provider registry
     * @param logger the logger
     * @return what was registered for each type of particle
     */
    @NotNull
    static Map<Identifier, Value> scan(@NotNull ConduitContext context, @NotNull ParticleProviderRegistryInfo registry, @NotNull Logger logger) {
        Map<Identifier, Value> providers = new HashMap<>();
        Consumer<ParticleProviderRegistration> listener = registration -> {
            Identifier type = type(registration.type());
            if (type == null) {
                logger.debug("Particle provider registration for {} could not be resolved", registration.type());
            } else if (registration.provider() != null) {
                providers.put(type, registration.provider());
            }
        };

        VirtualMachine vm = VirtualMachineFactory.create(context).await();
        vm.intercept(registry.registryClass());
        vm.capture(registry.captureChannel().get(), listener);
        vm.intercept(GlitchCoreParticleEvent.class);
        vm.capture(GlitchCoreParticleEvent.CAPTURE, listener);
        vm.execute();
        return providers;
    }

    private static Identifier type(Value value) {
        if (value == null) {
            return null;
        }

        Identifier registered = RegistryUtil.registeredId(BuiltInRegistries.PARTICLE_TYPE, value);
        return registered == null ? RegistryUtil.namedId(BuiltInRegistries.PARTICLE_TYPE, value) : registered;
    }
}
