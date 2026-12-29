package org.geysermc.hydraulic.entity.runtime;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.cloudburstmc.math.vector.Vector3f;
import org.geysermc.geyser.entity.type.BoatEntity;
import org.geysermc.geyser.entity.type.Entity;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.hydraulic.HydraulicImpl;
import org.geysermc.hydraulic.entity.RendererPose;
import org.geysermc.hydraulic.mixin.minecraft.EntityInvoker;
import org.jetbrains.annotations.NotNull;

/**
 * Seats the riders of custom entities where Java does, as Geyser only knows where the seats of vanilla's entities are.
 */
public final class RiderSeats {
    private RiderSeats() {
    }

    /**
     * Moves a rider to its seat once the server has worked out where that is.
     *
     * @param rider the rider
     * @param vehicle the entity it rides
     */
    public static void update(@NotNull Entity rider, @NotNull Entity vehicle) {
        GeyserSession session = rider.getSession();
        MinecraftServer server = HydraulicImpl.instance().server();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(session.javaUuid());
            net.minecraft.world.entity.Entity javaRider = player == null ? null : player.level().getEntity(rider.getEntityId());
            net.minecraft.world.entity.Entity javaVehicle = javaRider == null ? null : javaRider.getVehicle();
            if (javaVehicle == null || javaVehicle.getId() != vehicle.getEntityId()) {
                return;
            }

            float yaw = javaVehicle.getYRot() + (vehicle instanceof BoatEntity ? RendererPose.BOAT_TURN : 0);
            ((EntityInvoker) javaVehicle).hydraulic$positionRider(javaRider, (_, x, y, z) -> {
                Vec3 seat = new Vec3(x, y, z).subtract(javaVehicle.position()).yRot((float) Math.toRadians(yaw));
                double height = seat.y + rider.getJavaDefinition().offset() - vehicle.getJavaDefinition().offset();
                session.ensureInEventLoop(() -> {
                    rider.setRiderSeatPosition(Vector3f.from(seat.x, height, seat.z));
                    rider.updateBedrockMetadata();
                });
            });
        });
    }
}
