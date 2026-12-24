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
 * Whether a filter lets its items through or everything else.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.logistics.filter.FilterMenu",
        "com.zurrtum.create.content.logistics.filter.FilterMenu"
}, remap = false)
public abstract class FilterMenuMixin implements SettingsMenu {
    @Shadow
    public boolean respectNBT;
    @Shadow
    public boolean blacklist;

    @Override
    @NotNull
    public List<Setting> settings(@NotNull ServerPlayer player) {
        List<Component> lists = List.of(Component.translatable("create.gui.filter.allow_list"), Component.translatable("create.gui.filter.deny_list"));
        List<Component> data = List.of(Component.translatable("create.gui.filter.ignore_data"), Component.translatable("create.gui.filter.respect_data"));
        return List.of(
                Setting.choice(Component.literal("List"), lists, this.blacklist ? 1 : 0, value -> this.blacklist = value == 1),
                Setting.choice(Component.literal("Data"), data, this.respectNBT ? 1 : 0, value -> this.respectNBT = value == 1)
        );
    }
}
