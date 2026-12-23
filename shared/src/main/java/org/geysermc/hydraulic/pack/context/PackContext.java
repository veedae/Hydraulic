package org.geysermc.hydraulic.pack.context;

import com.google.common.collect.Lists;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.geysermc.conduit.ConduitContext;
import org.geysermc.hydraulic.HydraulicImpl;
import org.geysermc.hydraulic.pack.PackModule;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.geysermc.hydraulic.storage.ModStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;

/**
 * Represents the context of a pack.
 *
 * @param <T> the module type
 */
public class PackContext<T extends PackModule<T>> {
    private final HydraulicImpl hydraulic;
    private final ModInfo mod;
    private final T module;
    private final Logger logger;

    public PackContext(@NotNull HydraulicImpl hydraulic, @NotNull ModInfo mod, @NotNull T module) {
        this.hydraulic = hydraulic;
        this.mod = mod;
        this.module = module;
        this.logger = module.logger(mod);
    }

    /**
     * Gets the mod that owns this pack.
     *
     * @return the mod that owns this pack
     */
    @NotNull
    public ModInfo mod() {
        return this.mod;
    }

    /**
     * Gets the Hydraulic instance, for looking up mods other than the one that owns this pack.
     *
     * @return the Hydraulic instance
     */
    @NotNull
    public HydraulicImpl hydraulic() {
        return this.hydraulic;
    }

    /**
     * Gets the storage for the mod that owns this pack.
     *
     * @return the storage for the mod that owns this pack
     */
    @NotNull
    public ModStorage storage() {
        return this.hydraulic.modStorage(this.mod);
    }

    /**
     * Gets the module that this context is part of.
     *
     * @return the module that this context is part of
     */
    @NotNull
    public T module() {
        return this.module;
    }

    /**
     * Gets the logger for this pack.
     *
     * @return the logger for this pack
     */
    @NotNull
    public Logger logger() {
        return this.logger;
    }

    /**
     * Gets the values from the specified {@link Registry registry}
     * that are relevant for the {@link ModInfo mod} this pack is
     * part of.
     *
     * @param registry the registry to get the values from
     * @return the values from the specified registry that are relevant for this mod
     * @param <V> the type of the registry
     */
    @NotNull
    @SuppressWarnings("RedundantCast")
    public <V> List<V> registryValues(@NotNull DefaultedRegistry<? extends V> registry) {
        final List<Identifier> locations;
        if (registry == BuiltInRegistries.BLOCK) {
            locations = hydraulic.getPackManager()
                .getModsToBlocks()
                .get(mod.id());
        } else if (registry == BuiltInRegistries.ITEM) {
            locations = hydraulic.getPackManager()
                .getModsToItems()
                .get(mod.id());
        } else {
            locations = List.of();
        }
        return Lists.transform(locations, (k) -> {
            return registry.get(k).get().value();
        });
    }

    /**
     * Opens the mod's code for reading, including what only runs on the client.
     *
     * @return the code, or {@code null} if the mod has no jar on disk
     */
    @Nullable
    public ConduitContext modCode() {
        Collection<Path> origin = this.mod.origin();
        if (origin.isEmpty()) {
            this.logger.debug("Mod {} has no jar on disk, so its code can't be read", this.mod.id());
            return null;
        }

        this.logger.debug("Scanning {}", origin);
        ConduitContext conduit = ConduitContext.load(origin.toArray(Path[]::new));

        // A JiJ'd mod reports the jar it is nested inside, so its own classes are in a nested jar.
        for (Path jar : origin) {
            if (Files.isRegularFile(jar)) {
                conduit.addNestedJars(jar, "META-INF/jars");
            }
        }

        // Other mods' jars are resolved against but never scanned, as registrations are often routed through a library.
        for (Path jar : this.hydraulic.modJars()) {
            if (!origin.contains(jar)) {
                conduit.addContextJar(jar);
            }
        }

        return conduit;
    }
}
