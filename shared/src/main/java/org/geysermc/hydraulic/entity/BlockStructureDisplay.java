package org.geysermc.hydraulic.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.hydraulic.api.BlockStructure;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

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

        Map<BlockPos, List<Entity>> riders = this.entity.getPassengers().stream()
                .filter(passenger -> this.structure.seat(passenger) != null)
                .collect(Collectors.groupingBy(this.structure::seat));
        this.blocks.forEach((position, block) -> block.setRiders(riders.getOrDefault(position, List.of())));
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
                ShownBlock block = new ShownBlock(position, state);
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
        private final ShownEntity<FallingBlockEntity> shown;
        @Nullable
        private final ShownEntity<UsableBlock> usable;
        private List<Entity> riders = List.of();

        private ShownBlock(BlockPos position, BlockState state) {
            BlockStructure structure = BlockStructureDisplay.this.structure;
            Level level = BlockStructureDisplay.this.entity.level();
            Vec3 bottom = bottom(structure.structurePosition(position));

            this.state = state;
            this.shown = new ShownEntity<>(new FallingBlockEntity(EntityTypes.FALLING_BLOCK, level), Block.getId(state), bottom);
            this.usable = structure.isUsable(position) ? new ShownEntity<>(new UsableBlock(structure, position, level), 0, bottom) : null;
        }

        private void show(ServerPlayer player) {
            this.shown.show(player);
            if (this.usable != null) {
                this.usable.show(player);
                player.connection.send(this.usable.entity().ridersPacket(this.riders));
            }
        }

        private void hide(ServerPlayer player) {
            this.shown.hide(player);
            if (this.usable != null) {
                this.usable.hide(player);
            }
        }

        private void move(Vec3 center) {
            this.shown.move(bottom(center), BlockStructureDisplay.this.players);
            if (this.usable != null) {
                this.usable.move(bottom(center), BlockStructureDisplay.this.players);
            }
        }

        private void setRiders(List<Entity> riders) {
            if (this.usable != null && !riders.equals(this.riders)) {
                this.riders = riders;
                BlockStructureDisplay.this.players.forEach(player -> player.connection.send(this.usable.entity().ridersPacket(riders)));
            }
        }

        // The position of an entity is at its feet
        private static Vec3 bottom(Vec3 center) {
            return center.subtract(0, 0.5, 0);
        }
    }
}
