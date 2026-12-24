package org.geysermc.hydraulic.action;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import org.geysermc.cumulus.form.CustomForm;
import org.geysermc.cumulus.response.CustomFormResponse;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.hydraulic.api.BlockSettings;
import org.geysermc.hydraulic.api.Setting;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Lets Bedrock players change settings, such as the {@link BlockSettings} of a block.
 */
public final class SettingsForm {
    // More steps than this can't be chosen on a slider
    private static final int MAX_SLIDER_STEPS = 512;

    /**
     * Shows the settings of a block to a player.
     *
     * @param player the player
     * @param hit where the player used the block
     * @return false if the player can't change any settings here
     */
    public static boolean show(@NotNull ServerPlayer player, @NotNull BlockHitResult hit) {
        BlockEntity block = player.level().getBlockEntity(hit.getBlockPos());
        if (!(block instanceof BlockSettings holder) || !player.mayBuild() || !GeyserApi.api().isBedrockPlayer(player.getUUID())) {
            return false;
        }
        List<Setting> settings = holder.blockSettings(player, hit);
        if (settings.isEmpty()) {
            return false;
        }

        CustomForm.Builder form = create(block.getBlockState().getBlock().getName(), settings);
        form.validResultHandler(response -> player.level().getServer().execute(() -> {
            if (!block.isRemoved() && player.isWithinBlockInteractionRange(block.getBlockPos(), 1)) {
                change(settings, response);
                block.setChanged();
                player.level().sendBlockUpdated(block.getBlockPos(), block.getBlockState(), block.getBlockState(), Block.UPDATE_CLIENTS);
            }
        }));
        return GeyserApi.api().sendForm(player.getUUID(), form);
    }

    /**
     * Creates a form with some settings.
     *
     * @param title the title of the form
     * @param settings the settings
     * @return the form
     */
    @NotNull
    public static CustomForm.Builder create(@NotNull Component title, @NotNull List<Setting> settings) {
        CustomForm.Builder form = CustomForm.builder().title(title.getString());
        settings.forEach(setting -> addSetting(form, setting));
        return form;
    }

    /**
     * Changes the settings that a player gave another value.
     *
     * @param settings the settings in the form
     * @param response the values the player chose
     */
    public static void change(@NotNull List<Setting> settings, @NotNull CustomFormResponse response) {
        for (int i = 0; i < settings.size(); i++) {
            Setting setting = settings.get(i);
            String answer = response.get(i).getAsString();
            if (!answer.equals(setting.value())) {
                setting.change().accept(answer);
            }
        }
    }

    private static void addSetting(CustomForm.Builder form, Setting setting) {
        String name = setting.name().getString();
        if (!setting.options().isEmpty()) {
            form.dropdown(name, setting.options().stream().map(Component::getString).toList(), Integer.parseInt(setting.value()));
        } else if (setting.min() == setting.max()) {
            form.input(name, "", setting.value());
        } else if (setting.max() - setting.min() <= MAX_SLIDER_STEPS) {
            form.slider(name, setting.min(), setting.max(), 1, Integer.parseInt(setting.value()));
        } else {
            form.input(name + " (" + setting.min() + " - " + setting.max() + ")", "", setting.value());
        }
    }
}
