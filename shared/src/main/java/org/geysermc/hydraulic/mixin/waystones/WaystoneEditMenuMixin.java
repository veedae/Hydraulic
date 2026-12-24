package org.geysermc.hydraulic.mixin.waystones;

import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.api.WaystoneVisibility;
import net.blay09.mods.waystones.menu.WaystoneEditMenu;
import net.blay09.mods.waystones.network.message.ServerboundEditWaystonePacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.geysermc.hydraulic.api.Setting;
import org.geysermc.hydraulic.api.SettingsMenu;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;

/**
 * The name of a waystone, and who can see it.
 */
@Pseudo
@Mixin(value = WaystoneEditMenu.class, remap = false)
public abstract class WaystoneEditMenuMixin implements SettingsMenu {
    @Shadow
    public abstract Waystone getWaystone();

    @Shadow
    public abstract boolean canEdit();

    @Shadow
    public abstract Component getError();

    @Shadow
    public abstract List<WaystoneVisibility> getVisibilityOptions();

    @Override
    @NotNull
    public List<Setting> settings(@NotNull ServerPlayer player) {
        if (!this.canEdit()) {
            player.sendSystemMessage(this.getError());
            return List.of();
        }

        Waystone waystone = this.getWaystone();
        List<WaystoneVisibility> visibilities = this.getVisibilityOptions();
        List<Component> options = visibilities.stream()
                .<Component>map(visibility -> Component.translatable("gui.waystones.waystone_settings.visibility." + visibility.getSerializedName()))
                .toList();
        return List.of(
                Setting.text(
                        Component.literal("Name"),
                        waystone.getName().getString(),
                        name -> hydraulic$edit(player, waystone, name, waystone.getVisibility())
                ),
                Setting.choice(
                        Component.literal("Visibility"),
                        options,
                        Math.max(visibilities.indexOf(waystone.getVisibility()), 0),
                        option -> hydraulic$edit(player, waystone, waystone.getName().getString(), visibilities.get(option))
                )
        );
    }

    @Unique
    private static void hydraulic$edit(ServerPlayer player, Waystone waystone, String name, WaystoneVisibility visibility) {
        ServerboundEditWaystonePacket.handle(player, new ServerboundEditWaystonePacket(waystone.getWaystoneUid(), name, visibility));
    }
}
