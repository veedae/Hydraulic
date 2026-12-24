package org.geysermc.hydraulic.mixin.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.geysermc.hydraulic.api.BlockStructure;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

/**
 * Shows the contraptions of Create, on Fabric (Create Fly) and NeoForge, and lets Bedrock players use and drive them.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.contraptions.AbstractContraptionEntity",
        "com.zurrtum.create.content.contraptions.AbstractContraptionEntity"
}, remap = false)
public abstract class AbstractContraptionEntityMixin implements BlockStructure {
    @Unique
    private ContraptionAccessor hydraulic$contraption;

    // The Bedrock player who controls the contraption, and the block they do it with
    @Unique
    private ServerPlayer hydraulic$driver;
    @Unique
    private BlockPos hydraulic$controls;

    @Shadow
    public abstract Vec3 toGlobalVector(Vec3 localVec, float partialTicks);

    @Shadow
    public abstract boolean handlePlayerInteraction(Player player, BlockPos localPos, Direction side, InteractionHand interactionHand);

    @Shadow
    public abstract Optional<UUID> getControllingPlayer();

    @Shadow
    public abstract boolean control(BlockPos controlsLocalPos, Collection<Integer> heldControls, Player player);

    @Shadow
    public abstract void stopControlling(BlockPos controlsLocalPos);

    // Contraptions come from many places, like the saved world, but the entity ticks the storage of all of them
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "tickStorage"))
    private void hydraulic$rememberContraption(@Coerce Object contraption, @Coerce Object entity, Operation<Void> tickStorage) {
        this.hydraulic$contraption = (ContraptionAccessor) contraption;
        tickStorage.call(contraption, entity);
    }

    // Java players send the keys they press with a packet of Create
    @Inject(method = "tick", at = @At("TAIL"))
    private void hydraulic$drive(CallbackInfo ci) {
        if (this.hydraulic$driver == null) {
            return;
        }

        if (!this.hydraulic$isControlledBy(this.hydraulic$driver)) {
            this.hydraulic$driver = null;
        } else if (this.hydraulic$driver.isRemoved() || !this.control(this.hydraulic$controls, hydraulic$keys(this.hydraulic$driver), this.hydraulic$driver)) {
            this.stopControlling(this.hydraulic$controls);
        }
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

    @Override
    public boolean isUsable(@NotNull BlockPos block) {
        // Chests and the like have data
        return this.hydraulic$contraption.hydraulic$getSeats().contains(block)
                || this.hydraulic$contraption.hydraulic$getInteractors().containsKey(block)
                || this.hydraulic$contraption.hydraulic$getBlocks().get(block).nbt() != null;
    }

    @Override
    public boolean useBlock(@NotNull ServerPlayer player, @NotNull InteractionHand hand, @NotNull BlockPos block) {
        boolean used = this.handlePlayerInteraction(player, block, Direction.UP, hand);
        if (this.hydraulic$isControlledBy(player) && player != this.hydraulic$driver) {
            this.hydraulic$driver = player;
            this.hydraulic$controls = block;
        }
        return used;
    }

    @Override
    @Nullable
    public BlockPos seat(@NotNull Entity passenger) {
        return this.hydraulic$contraption == null ? null : this.hydraulic$contraption.hydraulic$getSeatOf(passenger.getUUID());
    }

    @Unique
    private boolean hydraulic$isControlledBy(ServerPlayer player) {
        return this.getControllingPlayer().filter(player.getUUID()::equals).isPresent();
    }

    @Unique
    private static List<Integer> hydraulic$keys(ServerPlayer player) {
        Input input = player.getLastClientInput();
        boolean[] keys = { input.forward(), input.backward(), input.left(), input.right(), input.jump(), input.shift() };
        return IntStream.range(0, keys.length).filter(key -> keys[key]).boxed().toList();
    }
}
