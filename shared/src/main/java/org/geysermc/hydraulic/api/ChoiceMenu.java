package org.geysermc.hydraulic.api;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * A menu without slots, in which players choose something from a list, such as where to teleport to.
 * <p>
 * Bedrock players get a form with a button for each choice.
 */
public interface ChoiceMenu {
    /**
     * Gets what a player can choose.
     *
     * @param player the player who opened the menu
     * @return the choices, in the order to show them in
     */
    @NotNull
    List<Choice> choices(@NotNull ServerPlayer player);

    /**
     * Something that can be chosen.
     *
     * @param name the text on the button
     * @param choose what happens when a player chooses it. The menu is still open then
     */
    record Choice(@NotNull Component name, @NotNull Runnable choose) {
    }
}
