package org.geysermc.hydraulic.storage;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import org.geysermc.hydraulic.Constants;
import org.geysermc.hydraulic.HydraulicImpl;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.jetbrains.annotations.NotNull;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Stores data relevant to a mod.
 */
public class ModStorage {
    private final Path pack;
    private final Map<Item, Identifier> itemBlocks = new HashMap<>();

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

    /**
     * Gets the blocks that only exist on Bedrock to show items in 3D, for items
     * that don't look the same as the block they place or don't place one.
     *
     * @return the identifier of the block for each item
     */
    @NotNull
    public Map<Item, Identifier> itemBlocks() {
        return this.itemBlocks;
    }
}
