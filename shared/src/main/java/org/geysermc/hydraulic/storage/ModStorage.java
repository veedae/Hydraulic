package org.geysermc.hydraulic.storage;

import org.geysermc.hydraulic.Constants;
import org.geysermc.hydraulic.HydraulicImpl;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.jetbrains.annotations.NotNull;

import java.nio.file.Path;

/**
 * Stores data relevant to a mod.
 */
public class ModStorage {
    private final Path pack;

    public ModStorage(@NotNull ModInfo mod) {
        this.pack = HydraulicImpl.instance().dataFolder(Constants.MOD_ID)
                .resolve("storage")
                .resolve(mod.id())
                .resolve(mod.id() + ".mcpack");
    }

    /**
     * Gets the path to the pack for this mod.
     *
     * @return the path to the pack
     */
    @NotNull
    public Path pack() {
        return this.pack;
    }
}
