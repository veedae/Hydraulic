package org.geysermc.hydraulic.util;

import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.entity.animation.Values;
import org.geysermc.hydraulic.entity.runtime.ValueEvaluator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Finds what mods registered from the values their code uses for it.
 */
public final class RegistryUtil {
    private RegistryUtil() {
    }

    /**
     * Gets the id of something by reading the field it's stored in, as everything is registered by the time mods are
     * scanned.
     *
     * @param registry the registry it is in
     * @param value the value
     * @return the id, or null if the value can't be read or isn't in the registry
     */
    @Nullable
    public static <T> Identifier registeredId(@NotNull Registry<T> registry, @NotNull Value value) {
        // Don't create anything, as that could try to register it again
        if (Values.contains(value, inner -> inner instanceof Value.Constructed || inner instanceof Value.StaticCall)) {
            return null;
        }

        try {
            Object read = new ValueEvaluator().evaluate(value, registry);
            return registry.stream()
                    .filter(registered -> registered == read)
                    .findFirst()
                    .flatMap(registry::getResourceKey)
                    .map(ResourceKey::identifier)
                    .orElse(null);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /**
     * Gets the id of something by its name, as the helpers of some libraries only take that and add the namespace of
     * the mod by themselves.
     *
     * @param registry the registry it is in
     * @param value the value
     * @return the id, or null if no name in the value is that of one thing from a mod
     */
    @Nullable
    public static Identifier namedId(@NotNull Registry<?> registry, @NotNull Value value) {
        Set<String> names = new HashSet<>();
        Values.find(value, inner -> {
            if (inner instanceof Value.Literal(String name)) {
                names.add(name);
            }
            return false;
        });

        List<Identifier> found = names.isEmpty() ? List.of() : registry.keySet().stream()
                .filter(id -> !id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE) && names.contains(id.getPath()))
                .toList();
        return found.size() == 1 ? found.getFirst() : null;
    }
}
