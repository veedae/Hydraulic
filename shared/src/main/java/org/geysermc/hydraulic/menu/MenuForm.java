package org.geysermc.hydraulic.menu;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.geysermc.cumulus.form.CustomForm;
import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.hydraulic.action.SettingsForm;
import org.geysermc.hydraulic.api.ChoiceMenu;
import org.geysermc.hydraulic.api.Setting;
import org.geysermc.hydraulic.api.SettingsMenu;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Shows menus without slots to Bedrock players as a form.
 */
final class MenuForm {
    private MenuForm() {
    }

    /**
     * Shows a menu to the player who opened it.
     *
     * @param player the player
     * @param menu the menu
     * @param title the title of the menu
     * @return false if the menu can't be shown as a form
     */
    static boolean show(@NotNull ServerPlayer player, @NotNull AbstractContainerMenu menu, @NotNull Component title) {
        if (!(menu instanceof ChoiceMenu) && !(menu instanceof SettingsMenu)) {
            return false;
        }

        // The menu isn't completely open yet
        whileOpen(player, menu, () -> {
            if (menu instanceof ChoiceMenu choiceMenu) {
                showChoices(player, menu, title, choiceMenu.choices(player));
            } else if (menu instanceof SettingsMenu settingsMenu) {
                showSettings(player, menu, title, settingsMenu);
            }
        });
        return true;
    }

    private static void showChoices(ServerPlayer player, AbstractContainerMenu menu, Component title, List<ChoiceMenu.Choice> choices) {
        SimpleForm.Builder form = SimpleForm.builder().title(title.getString());
        choices.forEach(choice -> form.button(choice.name().getString()));
        form.validResultHandler(response -> whileOpen(player, menu, choices.get(response.clickedButtonId()).choose()));
        form.closedOrInvalidResultHandler(() -> whileOpen(player, menu, player::closeContainer));
        GeyserApi.api().sendForm(player.getUUID(), form);
    }

    private static void showSettings(ServerPlayer player, AbstractContainerMenu menu, Component title, SettingsMenu settingsMenu) {
        List<Setting> settings = settingsMenu.settings(player);
        if (settings.isEmpty()) {
            player.closeContainer();
            return;
        }

        CustomForm.Builder form = SettingsForm.create(title, settings);
        form.validResultHandler(response -> whileOpen(player, menu, () -> {
            SettingsForm.change(settings, response);
            settingsMenu.submit(player);
            player.closeContainer();
        }));
        form.closedOrInvalidResultHandler(() -> whileOpen(player, menu, player::closeContainer));
        GeyserApi.api().sendForm(player.getUUID(), form);
    }

    /**
     * Does something on the server's thread a bit later, unless the menu was closed until then.
     */
    private static void whileOpen(ServerPlayer player, AbstractContainerMenu menu, Runnable action) {
        MinecraftServer server = player.level().getServer();
        server.schedule(new TickTask(server.getTickCount(), () -> {
            if (player.containerMenu == menu) {
                action.run();
            }
        }));
    }
}
