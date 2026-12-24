package org.geysermc.hydraulic.mixin.minecraft;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.hydraulic.api.BlockStructure;
import org.geysermc.hydraulic.entity.BlockStructureDisplay;
import org.geysermc.hydraulic.entity.CustomEntityTypes;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

// Has to run before the mixin for NeoForge, which changes the type in the packet
@Mixin(value = ServerEntity.class, priority = 900)
public class ServerEntityMixin {
    @Shadow
    @Final
    private Entity entity;

    @Unique
    @Nullable
    private BlockStructureDisplay hydraulic$structure;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void createDisplay(CallbackInfo ci) {
        if (this.entity instanceof BlockStructure structure) {
            this.hydraulic$structure = new BlockStructureDisplay(structure, this.entity);
        }
    }

    @Inject(method = "addPairing", at = @At("TAIL"))
    private void showStructure(ServerPlayer player, CallbackInfo ci) {
        if (this.hydraulic$structure != null) {
            this.hydraulic$structure.add(player);
        }
    }

    @Inject(method = "removePairing", at = @At("TAIL"))
    private void hideStructure(ServerPlayer player, CallbackInfo ci) {
        if (this.hydraulic$structure != null) {
            this.hydraulic$structure.remove(player);
        }
    }

    @Inject(method = "sendChanges", at = @At("TAIL"))
    private void moveStructure(CallbackInfo ci) {
        if (this.hydraulic$structure != null) {
            this.hydraulic$structure.tick();
        }
    }

    /**
     * The packet that is sent next only has the type of the entity
     */
    @Inject(method = "sendPairingData", at = @At("HEAD"))
    private void rememberEntity(ServerPlayer player, Consumer<Packet<ClientGamePacketListener>> broadcast, CallbackInfo ci) {
        CustomEntityTypes.remember(this.entity);
    }

    /**
     * Mods can send their entities with a packet of their own, often one that extends the game's, which Geyser doesn't know
     */
    @ModifyExpressionValue(
            method = "sendPairingData",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getAddEntityPacket(Lnet/minecraft/server/level/ServerEntity;)Lnet/minecraft/network/protocol/Packet;")
    )
    private Packet<?> sendVanillaPacket(Packet<?> packet, @Local(argsOnly = true) ServerPlayer player) {
        if (packet.getClass() == ClientboundAddEntityPacket.class || !GeyserApi.api().isBedrockPlayer(player.getUUID())) {
            return packet;
        }
        return new ClientboundAddEntityPacket(this.entity, (ServerEntity) (Object) this);
    }
}
