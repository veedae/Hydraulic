package org.geysermc.hydraulic.mixin.create;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import org.geysermc.hydraulic.api.BlockSettings;
import org.geysermc.hydraulic.api.Setting;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

/**
 * Which packages a frogport or postbox takes.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.logistics.packagePort.PackagePortBlockEntity",
        "com.zurrtum.create.content.logistics.packagePort.PackagePortBlockEntity"
}, remap = false)
public abstract class PackagePortBlockEntityMixin implements BlockSettings {
    @Shadow
    public boolean acceptsPackages;
    @Shadow
    public String addressFilter;

    @Shadow
    public abstract void filterChanged();

    @Override
    @NotNull
    public List<Setting> blockSettings(@NotNull ServerPlayer player, @NotNull BlockHitResult hit) {
        List<Component> modes = List.of(
                Component.translatable("create.gui.package_port.send_only"), Component.translatable("create.gui.package_port.send_and_receive")
        );
        return List.of(
                Setting.text(Component.translatable("create.gui.package_port.catch_packages"), this.addressFilter, address -> {
                    this.addressFilter = address;
                    this.filterChanged();
                }),
                Setting.choice(Component.literal("Mode"), modes, this.acceptsPackages ? 1 : 0, mode -> {
                    this.acceptsPackages = mode == 1;
                    this.filterChanged();
                })
        );
    }
}
