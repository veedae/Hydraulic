package org.geysermc.hydraulic.mixin.create;

import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import org.geysermc.hydraulic.api.BlockSetting;
import org.geysermc.hydraulic.api.BlockSettings;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;

/**
 * How much has to be in a container for a threshold switch to turn on and off.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.redstone.thresholdSwitch.ThresholdSwitchBlockEntity",
        "com.zurrtum.create.content.redstone.thresholdSwitch.ThresholdSwitchBlockEntity"
}, remap = false)
public abstract class ThresholdSwitchBlockEntityMixin implements BlockSettings {
    @Shadow
    public int onWhenAbove;
    @Shadow
    public int offWhenBelow;

    @Shadow
    public abstract int getMinLevel();

    @Shadow
    public abstract int getMaxLevel();

    @Shadow
    public abstract boolean isInverted();

    @Shadow
    public abstract void setInverted(boolean inverted);

    @Override
    @NotNull
    public List<BlockSetting> blockSettings(@NotNull ServerPlayer player, @NotNull BlockHitResult hit) {
        int min = Math.min(this.getMinLevel(), this.offWhenBelow);
        int max = Math.max(this.getMaxLevel(), this.onWhenAbove);
        List<Component> options = List.of(CommonComponents.GUI_NO, CommonComponents.GUI_YES);
        return List.of(
                BlockSetting.number(Component.literal("On when above"), min + 1, max, this.onWhenAbove, this::hydraulic$setOn),
                BlockSetting.number(Component.literal("Off when below"), min, max - 1, this.offWhenBelow, this::hydraulic$setOff),
                BlockSetting.choice(Component.literal("Inverted"), options, this.isInverted() ? 1 : 0, value -> this.setInverted(value == 1))
        );
    }

    @Unique
    private void hydraulic$setOn(int level) {
        this.onWhenAbove = level;
        this.hydraulic$setOff(this.offWhenBelow);
    }

    // The switch would never settle if it turned off above the level it turns on at
    @Unique
    private void hydraulic$setOff(int level) {
        this.offWhenBelow = Math.min(level, this.onWhenAbove - 1);
    }
}
