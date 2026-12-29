package org.geysermc.hydraulic.particle;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.Value;
import org.geysermc.conduit.asm.CallScanner;
import org.geysermc.hydraulic.util.RegistryUtil;
import org.jetbrains.annotations.NotNull;
import org.objectweb.asm.Type;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Scans a mod's jars for the providers it registers for its particles. Platforms and libraries each have their own
 * methods for that, which all take the type of particle and what makes it.
 */
final class ParticleScanner {
    private static final String REGISTER = "register";
    private static final String PARTICLE_TYPE = "(Lnet/minecraft/core/particles/ParticleType;L";

    private ParticleScanner() {
    }

    /**
     * Runs the scan.
     *
     * @param context the mod to scan
     * @param logger the logger
     * @return what was registered for each type of particle, which can be for different platforms
     */
    @NotNull
    static Map<Identifier, List<Value>> scan(@NotNull ConduitContext context, @NotNull Logger logger) {
        Map<Identifier, List<Value>> providers = new HashMap<>();
        new CallScanner(context.classLoader(), (_, name, descriptor) -> isRegistration(name, descriptor), call -> {
            // What the method is called on comes before its parameters
            List<Value> parameters = call.args().subList(call.args().size() - 2, call.args().size());
            Identifier type = type(parameters.getFirst());
            if (type == null) {
                logger.debug("Particle provider registration for {} could not be resolved", parameters.getFirst());
            } else {
                providers.computeIfAbsent(type, _ -> new ArrayList<>()).add(parameters.getLast());
            }
        }).scanAll();
        return providers;
    }

    private static boolean isRegistration(String name, String descriptor) {
        return name.startsWith(REGISTER) && descriptor.startsWith(PARTICLE_TYPE) && Type.getArgumentCount(descriptor) == 2;
    }

    private static Identifier type(Value value) {
        Identifier registered = RegistryUtil.registeredId(BuiltInRegistries.PARTICLE_TYPE, value);
        return registered == null ? RegistryUtil.namedId(BuiltInRegistries.PARTICLE_TYPE, value) : registered;
    }
}
