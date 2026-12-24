package org.geysermc.hydraulic.mixin.create;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.geysermc.hydraulic.api.BlockSettings;
import org.geysermc.hydraulic.api.Setting;
import org.geysermc.hydraulic.api.SettingsMenu;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

/**
 * The menus of Create's blocks have the settings of the block.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.foundation.gui.menu.MenuBase",
        "com.zurrtum.create.foundation.gui.menu.MenuBase"
}, remap = false)
public abstract class MenuBaseMixin implements SettingsMenu {
    @Shadow
    public Object contentHolder;

    @Shadow
    protected abstract void saveData(Object contentHolder);

    @Override
    @NotNull
    public List<Setting> settings(@NotNull ServerPlayer player) {
        if (!(this.contentHolder instanceof BlockEntity blockEntity) || !(blockEntity instanceof BlockSettings block)) {
            return List.of();
        }

        // The settings can depend on what is in the menu
        this.saveData(blockEntity);
        BlockPos pos = blockEntity.getBlockPos();
        return block.blockSettings(player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, true));
    }
}
