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
 * The name of an elevator's floor.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.contraptions.elevator.ElevatorContactBlockEntity",
        "com.zurrtum.create.content.contraptions.elevator.ElevatorContactBlockEntity"
}, remap = false)
public abstract class ElevatorContactBlockEntityMixin implements BlockSettings {
    @Shadow
    public String shortName;
    @Shadow
    public String longName;

    @Shadow
    public abstract void updateName(String shortName, String longName);

    @Override
    @NotNull
    public List<Setting> blockSettings(@NotNull ServerPlayer player, @NotNull BlockHitResult hit) {
        return List.of(
                Setting.text(Component.literal("Floor"), this.shortName, name -> this.updateName(name, this.longName)),
                Setting.text(Component.literal("Description"), this.longName, name -> this.updateName(this.shortName, name))
        );
    }
}
