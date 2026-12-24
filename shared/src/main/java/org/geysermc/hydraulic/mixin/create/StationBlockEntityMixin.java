package org.geysermc.hydraulic.mixin.create;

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
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.UUID;

/**
 * The name of a train station, and the train that is built at it.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.trains.station.StationBlockEntity",
        "com.zurrtum.create.content.trains.station.StationBlockEntity"
}, remap = false)
public abstract class StationBlockEntityMixin implements BlockSettings {
    @Unique
    private GlobalStationAccessor hydraulic$station;

    // Why the train couldn't be assembled
    @Unique
    private AssemblyExceptionAccessor hydraulic$problem;

    @Shadow
    public abstract boolean isAssembling();

    @Shadow
    public abstract boolean enterAssemblyMode(ServerPlayer player);

    @Shadow
    public abstract boolean exitAssemblyMode();

    @Shadow
    public abstract void assemble(UUID player);

    @Shadow
    public abstract boolean updateName(String name);

    @Inject(method = "getStation", at = @At("RETURN"))
    private void hydraulic$rememberStation(CallbackInfoReturnable<?> cir) {
        this.hydraulic$station = (GlobalStationAccessor) cir.getReturnValue();
    }

    @Inject(method = "exception", at = @At("HEAD"))
    private void hydraulic$rememberProblem(@Coerce Object problem, int carriage, CallbackInfo ci) {
        this.hydraulic$problem = (AssemblyExceptionAccessor) problem;
    }

    @Override
    @NotNull
    public List<BlockSetting> blockSettings(@NotNull ServerPlayer player, @NotNull BlockHitResult hit) {
        if (this.isAssembling()) {
            List<Component> options = List.of(Component.literal("Keep building"), Component.literal("Assemble"), Component.literal("Stop building"));
            return List.of(BlockSetting.choice(Component.literal("Train"), options, 0, option -> {
                if (option == 1) {
                    this.hydraulic$assemble(player);
                } else {
                    this.exitAssemblyMode();
                }
            }));
        }

        if (this.hydraulic$station == null) {
            return List.of();
        }
        List<Component> options = List.of(Component.literal("Leave as it is"), Component.literal("Build or take apart"));
        return List.of(
                BlockSetting.text(Component.literal("Name"), this.hydraulic$station.hydraulic$getName(), this::updateName),
                BlockSetting.choice(Component.literal("Train"), options, 0, option -> this.enterAssemblyMode(player))
        );
    }

    @Unique
    private void hydraulic$assemble(ServerPlayer player) {
        this.assemble(player.getUUID());
        if (this.hydraulic$problem == null) {
            this.exitAssemblyMode();
        } else {
            player.sendSystemMessage(this.hydraulic$problem.hydraulic$getComponent());
        }
    }
}
