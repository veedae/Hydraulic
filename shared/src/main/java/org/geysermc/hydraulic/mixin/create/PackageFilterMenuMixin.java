package org.geysermc.hydraulic.mixin.create;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.geysermc.hydraulic.api.Setting;
import org.geysermc.hydraulic.api.SettingsMenu;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

/**
 * The address that a package filter looks for.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.logistics.filter.PackageFilterMenu",
        "com.zurrtum.create.content.logistics.filter.PackageFilterMenu"
}, remap = false)
public abstract class PackageFilterMenuMixin implements SettingsMenu {
    @Shadow
    public String address;

    @Override
    @NotNull
    public List<Setting> settings(@NotNull ServerPlayer player) {
        return List.of(Setting.text(Component.translatable("create.gui.stock_keeper.package_address"), this.address, value -> this.address = value));
    }
}
