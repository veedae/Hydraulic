package org.geysermc.hydraulic.mixin.create;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import org.geysermc.hydraulic.api.BlockSetting;
import org.geysermc.hydraulic.api.BlockSettings;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Collection;
import java.util.List;

/**
 * The machines of Create have a behaviour for each of their settings.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.foundation.blockEntity.SmartBlockEntity",
        "com.zurrtum.create.foundation.blockEntity.SmartBlockEntity"
}, remap = false)
public abstract class SmartBlockEntityMixin implements BlockSettings {
    @Shadow
    public abstract Collection<?> getAllBehaviours();

    @Override
    @NotNull
    public List<BlockSetting> blockSettings(@NotNull ServerPlayer player, @NotNull BlockHitResult hit) {
        return this.getAllBehaviours().stream()
                .filter(BlockSettings.class::isInstance)
                .flatMap(behaviour -> ((BlockSettings) behaviour).blockSettings(player, hit).stream())
                .toList();
    }
}
