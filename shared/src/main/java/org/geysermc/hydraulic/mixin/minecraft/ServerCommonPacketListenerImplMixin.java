package org.geysermc.hydraulic.mixin.minecraft;

import io.netty.channel.ChannelFutureListener;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.hydraulic.entity.VanillaLookalikes;
import org.geysermc.hydraulic.entity.runtime.SyncedValues;
import org.geysermc.hydraulic.menu.BedrockMenu;
import org.geysermc.hydraulic.particle.ModdedParticles;
import org.geysermc.hydraulic.util.VanillaIds;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Sanitizes packets with modded info so Bedrock players see what mods add in a form Geyser can read.
 */
@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class ServerCommonPacketListenerImplMixin {
    // Mods can add more, such as for trinkets, which Geyser doesn't have a place for
    @Unique
    private static final int INVENTORY_SLOTS = InventoryMenu.SHIELD_SLOT + 1;

    @Inject(
            method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void hydraulic$showParticles(Packet<?> packet, @Nullable ChannelFutureListener listener, CallbackInfo ci) {
        if (packet instanceof ClientboundLevelParticlesPacket particles && ModdedParticles.isModded(particles.particle())
                && (Object) this instanceof ServerGamePacketListenerImpl game && this.hydraulic$isBedrock()) {
            ModdedParticles.show(game.player, particles);
            ci.cancel();
        }
    }

    /**
     * Leaves out what Geyser can't read, such as opening the menu of a mod, which {@link BedrockMenu} replaces.
     */
    @Inject(
            method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void hydraulic$leaveOut(Packet<?> packet, @Nullable ChannelFutureListener listener, CallbackInfo ci) {
        boolean unreadable = switch (packet) {
            case ClientboundOpenScreenPacket opened -> BedrockMenu.isModded(opened.getType());
            case ClientboundContainerSetSlotPacket slot -> slot.getContainerId() == InventoryMenu.CONTAINER_ID && slot.getSlot() >= INVENTORY_SLOTS;
            default -> hydraulic$isAddedToProtocol(packet);
        };

        if (unreadable && this.hydraulic$isBedrock()) {
            ci.cancel();
        }
    }

    @ModifyVariable(
            method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private Packet<?> hydraulic$forBedrock(Packet<?> packet) {
        if (!(packet instanceof ClientboundSoundPacket || packet instanceof ClientboundSoundEntityPacket || packet instanceof ClientboundContainerSetContentPacket
                || packet instanceof ClientboundAddEntityPacket || packet instanceof ClientboundSetEntityDataPacket
                || packet instanceof ClientboundBundlePacket) || !this.hydraulic$isBedrock()) {
            return packet;
        }

        return this.hydraulic$translate(packet);
    }

    @Unique
    @SuppressWarnings("unchecked")
    private Packet<?> hydraulic$translate(Packet<?> packet) {
        if (packet instanceof ClientboundBundlePacket bundle) {
            List<Packet<? super ClientGamePacketListener>> packets = new ArrayList<>();
            for (Packet<? super ClientGamePacketListener> inner : bundle.subPackets()) {
                if (!hydraulic$isAddedToProtocol(inner)) {
                    packets.add((Packet<? super ClientGamePacketListener>) this.hydraulic$translate(inner));
                }
            }

            return new ClientboundBundlePacket(packets);
        }

        if (packet instanceof ClientboundAddEntityPacket added) {
            Entity entity = this.hydraulic$entity(added.getId());
            return entity == null ? added : VanillaLookalikes.disguise(added, entity);
        }

        if (packet instanceof ClientboundSetEntityDataPacket data) {
            return SyncedValues.forGeyser(data, this.hydraulic$entity(data.id()));
        }

        if (packet instanceof ClientboundContainerSetContentPacket content && content.containerId() == InventoryMenu.CONTAINER_ID && content.items().size() > INVENTORY_SLOTS) {
            return new ClientboundContainerSetContentPacket(content.containerId(), content.stateId(), content.items().subList(0, INVENTORY_SLOTS), content.carriedItem());
        }

        if (packet instanceof ClientboundSoundPacket sound && hydraulic$isModded(sound.getSound())) {
            return new ClientboundSoundPacket(Holder.direct(sound.getSound().value()), sound.getSource(),
                    sound.getX(), sound.getY(), sound.getZ(), sound.getVolume(), sound.getPitch(), sound.getSeed());
        }

        if (packet instanceof ClientboundSoundEntityPacket sound && hydraulic$isModded(sound.getSound())) {
            Entity entity = this.hydraulic$entity(sound.getId());
            if (entity != null) {
                return new ClientboundSoundEntityPacket(Holder.direct(sound.getSound().value()), sound.getSource(),
                        entity, sound.getVolume(), sound.getPitch(), sound.getSeed());
            }
        }

        return packet;
    }

    @Unique
    @Nullable
    private Entity hydraulic$entity(int id) {
        if (!((Object) this instanceof ServerGamePacketListenerImpl game)) {
            return null;
        }

        // The player itself isn't in a level yet while it changes dimension
        return id == game.player.getId() ? game.player : game.player.level().getEntity(id);
    }

    @Unique
    private boolean hydraulic$isBedrock() {
        return GeyserApi.api().isBedrockPlayer(((ServerCommonPacketListenerImpl) (Object) this).getOwner().id());
    }

    // Mods normally use custom payloads, which Geyser ignores, but some add packets of their own
    @Unique
    private static boolean hydraulic$isAddedToProtocol(Packet<?> packet) {
        return !VanillaIds.isVanilla(packet.type().id());
    }

    @Unique
    private static boolean hydraulic$isModded(Holder<SoundEvent> sound) {
        return sound.unwrapKey().map(key -> !key.identifier().getNamespace().equals("minecraft")).orElse(false);
    }
}
