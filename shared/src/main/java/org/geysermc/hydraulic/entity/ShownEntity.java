package org.geysermc.hydraulic.entity;

import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionPath;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

/**
 * An entity that only exists for some players, not in the world.
 *
 * @param <T> the type of the entity
 */
final class ShownEntity<T extends Entity> {
    private final T entity;
    private final int data;

    /**
     * @param entity the entity, which isn't in a world
     * @param data what the packet that adds the entity says about it, which depends on its type
     * @param position where the entity is
     */
    ShownEntity(@NotNull T entity, int data, @NotNull Vec3 position) {
        this.entity = entity;
        this.data = data;
        this.entity.setNoGravity(true);
        // Geyser moves entities that aren't on the ground
        this.entity.setOnGround(true);
        this.entity.setPos(position);
    }

    @NotNull
    T entity() {
        return this.entity;
    }

    void show(@NotNull ServerPlayer player) {
        player.connection.send(new ClientboundAddEntityPacket(
                this.entity.getId(), this.entity.getUUID(), this.entity.getX(), this.entity.getY(), this.entity.getZ(), 0, 0,
                this.entity.getType(), this.data, Vec3.ZERO, 0
        ));
        this.sendData(player);
        player.connection.send(this.positionPacket());
    }

    void hide(@NotNull ServerPlayer player) {
        player.connection.send(new ClientboundRemoveEntitiesPacket(this.entity.getId()));
    }

    void sendData(@NotNull ServerPlayer player) {
        player.connection.send(new ClientboundSetEntityDataPacket(this.entity.getId(), this.entity.getEntityData().getNonDefaultValues()));
    }

    void move(@NotNull Vec3 position, @NotNull Collection<ServerPlayer> players) {
        if (!position.equals(this.entity.position())) {
            this.entity.setPos(position);
            ClientboundEntityPositionSyncPacket packet = this.positionPacket();
            players.forEach(player -> player.connection.send(packet));
        }
    }

    private ClientboundEntityPositionSyncPacket positionPacket() {
        return new ClientboundEntityPositionSyncPacket(this.entity.getId(), PositionPath.of(this.entity.position()), 0, 0, this.entity.onGround());
    }
}
