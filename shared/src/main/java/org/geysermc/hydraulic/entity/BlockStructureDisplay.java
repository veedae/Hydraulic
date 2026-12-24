package org.geysermc.hydraulic.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.PositionPath;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.hydraulic.api.BlockStructure;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Shows a {@link BlockStructure} to Bedrock players, with a falling block that doesn't fall for each of its blocks.
 * They only exist for the players, not in the world.
 */
public final class BlockStructureDisplay {
    private static final int MAX_BLOCKS = 512;
    private static final int TICKS_BETWEEN_BLOCK_CHANGES = 20;

    private final BlockStructure structure;
    private final Entity entity;
    private final Map<BlockPos, ShownBlock> blocks = new HashMap<>();
    private final Set<ServerPlayer> players = new HashSet<>();
    private int ticks;

    public BlockStructureDisplay(@NotNull BlockStructure structure, @NotNull Entity entity) {
        this.structure = structure;
        this.entity = entity;
    }

    /**
     * Shows the structure to a player, if they are on Bedrock.
     *
     * @param player the player that can see the entity from now on
     */
    public void add(@NotNull ServerPlayer player) {
        if (GeyserApi.api().isBedrockPlayer(player.getUUID()) && this.players.add(player)) {
            this.blocks.values().forEach(block -> block.show(player));
        }
    }

    /**
     * Hides the structure from a player.
     *
     * @param player the player that can't see the entity anymore
     */
    public void remove(@NotNull ServerPlayer player) {
        if (this.players.remove(player)) {
            this.blocks.values().forEach(block -> block.hide(player));
        }
    }

    /**
     * Moves the blocks to where they are now.
     */
    public void tick() {
        if (this.players.isEmpty()) {
            return;
        }

        if (this.ticks++ % TICKS_BETWEEN_BLOCK_CHANGES == 0) {
            this.updateBlocks();
        }
        this.blocks.forEach((position, block) -> block.move(this.structure.structurePosition(position)));
    }

    private void updateBlocks() {
        Map<BlockPos, BlockState> states = new HashMap<>(this.structure.structureBlocks());
        Rotation rotation = this.rotation();
        states.replaceAll((position, state) -> state.rotate(rotation));

        this.blocks.entrySet().removeIf(entry -> {
            ShownBlock block = entry.getValue();
            boolean changed = block.state != states.get(entry.getKey());
            if (changed) {
                this.players.forEach(block::hide);
            }
            return changed;
        });

        states.forEach((position, state) -> {
            if (this.blocks.size() < MAX_BLOCKS && !this.blocks.containsKey(position) && isVisible(states, position, state)) {
                ShownBlock block = new ShownBlock(state, this.structure.structurePosition(position));
                this.blocks.put(position, block);
                this.players.forEach(block::show);
            }
        });
    }

    // Entities on Bedrock can't turn a block, so the blocks face the closest direction that they can be placed in
    private Rotation rotation() {
        Vec3 east = this.structure.structurePosition(BlockPos.ZERO.east()).subtract(this.structure.structurePosition(BlockPos.ZERO));
        if (Math.abs(east.z) > Math.abs(east.x)) {
            return east.z > 0 ? Rotation.CLOCKWISE_90 : Rotation.COUNTERCLOCKWISE_90;
        }
        return east.x < 0 ? Rotation.CLOCKWISE_180 : Rotation.NONE;
    }

    private static boolean isVisible(Map<BlockPos, BlockState> states, BlockPos position, BlockState state) {
        if (state.getRenderShape() == RenderShape.INVISIBLE) {
            return false;
        }

        for (Direction direction : Direction.values()) {
            BlockState neighbor = states.get(position.relative(direction));
            if (neighbor == null || !neighbor.isSolidRender()) {
                return true;
            }
        }
        return false;
    }

    private final class ShownBlock {
        private final BlockState state;
        private final FallingBlockEntity shown;

        private ShownBlock(BlockState state, Vec3 center) {
            this.state = state;
            this.shown = new FallingBlockEntity(EntityTypes.FALLING_BLOCK, BlockStructureDisplay.this.entity.level());
            this.shown.setNoGravity(true);
            this.shown.setPos(bottom(center));
        }

        private void show(ServerPlayer player) {
            player.connection.send(new ClientboundAddEntityPacket(
                    this.shown.getId(), this.shown.getUUID(), this.shown.getX(), this.shown.getY(), this.shown.getZ(), 0, 0,
                    this.shown.getType(), Block.getId(this.state), Vec3.ZERO, 0
            ));
            player.connection.send(new ClientboundSetEntityDataPacket(this.shown.getId(), this.shown.getEntityData().getNonDefaultValues()));
        }

        private void hide(ServerPlayer player) {
            player.connection.send(new ClientboundRemoveEntitiesPacket(this.shown.getId()));
        }

        private void move(Vec3 center) {
            Vec3 position = bottom(center);
            if (!position.equals(this.shown.position())) {
                this.shown.setPos(position);
                var packet = new ClientboundEntityPositionSyncPacket(this.shown.getId(), PositionPath.of(position), 0, 0, false);
                BlockStructureDisplay.this.players.forEach(player -> player.connection.send(packet));
            }
        }

        // The position of an entity is at its feet
        private static Vec3 bottom(Vec3 center) {
            return center.subtract(0, 0.5, 0);
        }
    }
}
