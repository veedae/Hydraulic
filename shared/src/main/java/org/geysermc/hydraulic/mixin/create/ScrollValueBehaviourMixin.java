package org.geysermc.hydraulic.mixin.create;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import org.geysermc.hydraulic.api.BlockSetting;
import org.geysermc.hydraulic.api.BlockSettings;
import org.geysermc.hydraulic.util.FormatUtil;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Arrays;
import java.util.List;

/**
 * A number, like the speed of a motor, or one of some options.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour",
        "com.zurrtum.create.foundation.blockEntity.behaviour.scrollValue.ServerScrollValueBehaviour"
}, remap = false)
public abstract class ScrollValueBehaviourMixin implements BlockSettings {
    @Shadow
    protected int min;
    @Shadow
    protected int max;

    @Shadow
    public abstract int getValue();

    @Shadow
    public abstract void setValue(int value);

    @Override
    @NotNull
    public List<BlockSetting> blockSettings(@NotNull ServerPlayer player, @NotNull BlockHitResult hit) {
        if (this instanceof ScrollOptionBehaviourAccessor behaviour) {
            List<Component> options = Arrays.stream(behaviour.hydraulic$getOptions())
                    .<Component>map(option -> Component.literal(FormatUtil.readableName(option.name())))
                    .toList();
            return List.of(BlockSetting.choice(Component.literal("Mode"), options, this.getValue(), this::setValue));
        }
        return List.of(BlockSetting.number(Component.literal("Value"), this.min, this.max, this.getValue(), this::hydraulic$change));
    }

    @Unique
    private void hydraulic$change(int value) {
        this.setValue(value);
        // A chassis stores one more than it's told to
        this.setValue(value - (this.getValue() - value));
    }
}
