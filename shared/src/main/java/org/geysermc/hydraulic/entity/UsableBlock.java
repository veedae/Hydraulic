package org.geysermc.hydraulic.entity;

import com.google.common.collect.MapMaker;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.geysermc.hydraulic.api.BlockStructure;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Map;

/**
 * An invisible entity in the place of a block of a {@link BlockStructure}. Bedrock players tap it to use the block, and ride it
 * when they sit on the block. It only exists for the players, not in the world.
 */
public final class UsableBlock extends Interaction {
    private static final Map<Integer, UsableBlock> BY_ID = new MapMaker().weakValues().makeMap();

    private final BlockStructure structure;
    private final BlockPos block;

    UsableBlock(@NotNull BlockStructure structure, @NotNull BlockPos block, @NotNull Level level) {
        super(EntityTypes.INTERACTION, level);
        this.structure = structure;
        this.block = block;
        BY_ID.put(this.getId(), this);
    }

    /**
     * Finds the block that a player tapped.
     *
     * @param id the ID of the tapped entity
     * @return the block, or {@code null} if the entity isn't one
     */
    @Nullable
    public static UsableBlock find(int id) {
        return BY_ID.get(id);
    }

    @Override
    @NotNull
    public InteractionResult interact(@NotNull Player player, @NotNull InteractionHand hand, @NotNull Vec3 location) {
        boolean used = this.structure.useBlock((ServerPlayer) player, hand, this.block);
        return used ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
    }

    // The packet can only be created from an entity that really has the riders
    @NotNull
    ClientboundSetPassengersPacket ridersPacket(@NotNull Collection<Entity> riders) {
        FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
        packet.writeVarInt(this.getId());
        packet.writeVarIntArray(riders.stream().mapToInt(Entity::getId).toArray());
        return ClientboundSetPassengersPacket.STREAM_CODEC.decode(packet);
    }
}
