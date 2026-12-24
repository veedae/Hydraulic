package org.geysermc.hydraulic.mixin.create;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.geysermc.hydraulic.api.BlockStructure;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.Map;

/**
 * Shows the contraptions of Create, on Fabric (Create Fly) and NeoForge.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.contraptions.AbstractContraptionEntity",
        "com.zurrtum.create.content.contraptions.AbstractContraptionEntity"
}, remap = false)
public abstract class AbstractContraptionEntityMixin implements BlockStructure {
    @Unique
    private ContraptionAccessor hydraulic$contraption;

    @Shadow
    public abstract Vec3 toGlobalVector(Vec3 localVec, float partialTicks);

    @Inject(method = "setContraption", at = @At("HEAD"))
    private void hydraulic$rememberContraption(@Coerce Object contraption, CallbackInfo ci) {
        this.hydraulic$contraption = (ContraptionAccessor) contraption;
    }

    @Override
    @NotNull
    public Map<BlockPos, BlockState> structureBlocks() {
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        if (this.hydraulic$contraption != null) {
            this.hydraulic$contraption.hydraulic$getBlocks().forEach((position, block) -> blocks.put(position, block.state()));
        }
        return blocks;
    }

    @Override
    @NotNull
    public Vec3 structurePosition(@NotNull BlockPos block) {
        return this.toGlobalVector(Vec3.atCenterOf(block), 1);
    }
}
