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
 * Shows menus and their settings to Bedrock players as forms.
 */
final class MenuForm {
    private MenuForm() {
    }

    /**
     * Shows a menu to the player who opened it, unless it has slots.
     *
     * @param player the player
     * @param menu the menu
     * @param title the title of the menu
     * @return false if the menu can't be shown as a form
     */
    static boolean show(@NotNull ServerPlayer player, @NotNull AbstractContainerMenu menu, @NotNull Component title) {
        boolean hasSlots = MenuLayout.slots(menu).stream().anyMatch(slot -> !slot.isInventory());
        if (!(menu instanceof ChoiceMenu) && (!(menu instanceof SettingsMenu) || hasSlots)) {
            return false;
        }

        // The menu isn't completely open yet
        whileOpen(player, menu, () -> {
            if (menu instanceof ChoiceMenu choiceMenu) {
                showChoices(player, menu, title, choiceMenu.choices(player));
            } else if (menu instanceof SettingsMenu settingsMenu) {
                showSettings(player, menu, title, settingsMenu, player::closeContainer);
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

    /**
     * Shows the settings of a menu.
     *
     * @param player the player
     * @param menu the menu
     * @param title the title of the form
     * @param settingsMenu the menu again
     * @param closed what to do once the form is closed, if the menu is still open
     */
    static void showSettings(@NotNull ServerPlayer player, @NotNull AbstractContainerMenu menu, @NotNull Component title,
                             @NotNull SettingsMenu settingsMenu, @NotNull Runnable closed) {
        List<Setting> settings = settingsMenu.settings(player);
        if (settings.isEmpty()) {
            closed.run();
            return;
        }

        CustomForm.Builder form = SettingsForm.create(title, settings);
        form.validResultHandler(response -> whileOpen(player, menu, () -> {
            SettingsForm.change(settings, response);
            settingsMenu.submit(player);
            closed.run();
        }));
        form.closedOrInvalidResultHandler(() -> whileOpen(player, menu, closed));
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
