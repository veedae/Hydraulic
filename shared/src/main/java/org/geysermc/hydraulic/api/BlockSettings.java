package org.geysermc.hydraulic.api;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * A block entity with settings that are changed on a screen that only exists on Java. Bedrock players get a form with
 * them when they use the block while sneaking, without holding an item.
 *
 * <p>Mods can implement this on their block entity.</p>
 */
public interface BlockSettings {
    /**
     * Gets the settings that a player can change.
     *
     * @param player the player
     * @param hit where the player used the block
     * @return the settings, empty if there are none
     */
    @NotNull
    List<BlockSetting> blockSettings(@NotNull ServerPlayer player, @NotNull BlockHitResult hit);
}
