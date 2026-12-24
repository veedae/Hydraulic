package org.geysermc.hydraulic.api;

import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * A menu in which players change settings, such as the name of a waystone.
 * <p>
 * Bedrock players get a form with the settings. If the menu also has slots, a button next to them opens the form.
 */
public interface SettingsMenu {
    /**
     * Gets the settings that a player can change.
     *
     * @param player the player who opened the menu
     * @return the settings, empty if there are none that the player may change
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
