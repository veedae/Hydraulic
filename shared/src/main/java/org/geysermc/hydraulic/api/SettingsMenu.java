package org.geysermc.hydraulic.api;

import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * A menu without slots, in which players change settings, such as the name of a waystone.
 * <p>
 * Bedrock players get a form with the settings.
 */
public interface SettingsMenu {
    /**
     * Gets the settings that a player can change.
     *
     * @param player the player who opened the menu
     * @return the settings, empty if the player may not change them
     */
    @NotNull
    List<Setting> settings(@NotNull ServerPlayer player);

    /**
     * Called after the settings that the player gave another value were changed.
     *
     * @param player the player
     */
    default void submit(@NotNull ServerPlayer player) {
    }
}
