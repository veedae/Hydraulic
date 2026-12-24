package org.geysermc.hydraulic.mixin.waystones;

import net.blay09.mods.waystones.api.MutablePersonalizedWaystone;
import net.blay09.mods.waystones.menu.WaystoneSelectionMenu;
import net.blay09.mods.waystones.network.message.ServerboundSelectWaystonePacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.geysermc.hydraulic.api.ChoiceMenu;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Collection;
import java.util.List;

/**
 * Lets players choose the waystone to teleport to.
 */
@Pseudo
@Mixin(value = WaystoneSelectionMenu.class, remap = false)
public abstract class WaystoneSelectionMenuMixin implements ChoiceMenu {
    @Shadow
    public abstract Collection<MutablePersonalizedWaystone> getWaystones();

    @Override
    @NotNull
    public List<Choice> choices(@NotNull ServerPlayer player) {
        return this.getWaystones().stream()
                .map(waystone -> new Choice(
                        hydraulic$name(waystone.getEffectiveName()),
                        () -> ServerboundSelectWaystonePacket.handle(player, new ServerboundSelectWaystonePacket(waystone.getWaystoneUid()))
                ))
                .toList();
    }

    @Unique
    private static Component hydraulic$name(Component name) {
        return name.getString().isEmpty() ? Component.translatable("gui.waystones.waystone_selection.unnamed_waystone") : name;
    }
}
