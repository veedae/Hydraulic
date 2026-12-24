package org.geysermc.hydraulic.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.hydraulic.api.ItemHolder;
import org.geysermc.hydraulic.block.BlockItems;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Shows the items that blocks and entities around a Bedrock player hold, with an item that doesn't fall for each of them.
 * They only exist for the player, not in the world.
 */
public final class ItemHolderDisplay {
    private static final int CHUNK_RADIUS = 2;
    private static final int ENTITY_RADIUS = SectionPos.sectionToBlockCoord(CHUNK_RADIUS);
    private static final int MAX_ITEMS = 256;
    private static final int TICKS_BETWEEN_UPDATES = 2;

    private final ServerPlayer player;
    private final Map<ItemStack, ShownEntity<ItemEntity>> items = new IdentityHashMap<>();
    // What the player was told about blocks that aren't an ItemHolder
    private final Map<BlockEntity, Map<ItemStack, Vec3>> received = new WeakHashMap<>();

    public ItemHolderDisplay(@NotNull ServerPlayer player) {
        this.player = player;
    }

    /**
     * Finds the items in blocks that a packet tells the player about.
     *
     * @param packet the packet, which is sent to the player
     */
    public void receive(@NotNull Packet<?> packet) {
        switch (packet) {
            case ClientboundBundlePacket bundle -> bundle.subPackets().forEach(this::receive);
            case ClientboundLevelChunkWithLightPacket chunk ->
                    chunk.chunkData().forEachBlockEntityTag(chunk.x(), chunk.z(), (position, type, tag) -> this.receive(position, tag));
            case ClientboundBlockEntityDataPacket block -> this.receive(block.getPos(), block.getTag());
            default -> {
            }
        }
    }

    private void receive(BlockPos position, @Nullable CompoundTag tag) {
        BlockEntity blockEntity = this.player.level().getBlockEntity(position);
        if (blockEntity != null && tag != null && BlockItems.isDrawn(blockEntity)) {
            Map<ItemStack, Vec3> before = this.received.getOrDefault(blockEntity, Map.of());
            Map<ItemStack, Vec3> items = new HashMap<>();
            // Items that are still there have to keep their stack, or they would disappear for a moment
            BlockItems.find(blockEntity, tag).forEach((stack, place) -> items.put(before.keySet().stream()
                    .filter(other -> !items.containsKey(other) && ItemStack.matches(other, stack))
                    .findFirst().orElse(stack), place));
            this.received.put(blockEntity, items);
        }
    }

    /**
     * Shows, moves and hides the items, if the player is on Bedrock.
     */
    public void tick() {
        if (this.player.tickCount % TICKS_BETWEEN_UPDATES != 0 || !GeyserApi.api().isBedrockPlayer(this.player.getUUID())) {
            return;
        }

        Map<ItemStack, Vec3> itemsAround = this.itemsAround();
        this.items.entrySet().removeIf(entry -> {
            boolean gone = !itemsAround.containsKey(entry.getKey());
            if (gone) {
                entry.getValue().hide(this.player);
            }
            return gone;
        });
        itemsAround.forEach(this::show);
    }

    private Map<ItemStack, Vec3> itemsAround() {
        Map<ItemStack, Vec3> itemsAround = new IdentityHashMap<>();
        ServerLevel level = this.player.level();
        ChunkPos center = this.player.chunkPosition();
        for (int x = center.x() - CHUNK_RADIUS; x <= center.x() + CHUNK_RADIUS; x++) {
            for (int z = center.z() - CHUNK_RADIUS; z <= center.z() + CHUNK_RADIUS; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    itemsAround.putAll(blockEntity instanceof ItemHolder holder ? holder.shownItems() : this.received.getOrDefault(blockEntity, Map.of()));
                }
            }
        }
        AABB area = AABB.ofSize(this.player.position(), ENTITY_RADIUS * 2, ENTITY_RADIUS * 2, ENTITY_RADIUS * 2);
        for (Entity entity : level.getEntities(this.player, area, ItemHolder.class::isInstance)) {
            itemsAround.putAll(((ItemHolder) entity).shownItems());
        }
        return itemsAround;
    }

    private void show(ItemStack stack, Vec3 position) {
        ShownEntity<ItemEntity> shown = this.items.get(stack);
        if (shown == null) {
            if (!stack.isEmpty() && this.items.size() < MAX_ITEMS) {
                ItemEntity item = new ItemEntity(this.player.level(), position.x(), position.y(), position.z(), stack.copy());
                shown = new ShownEntity<>(item, 0, position);
                this.items.put(stack, shown);
                shown.show(this.player);
            }
            return;
        }

        if (!ItemStack.matches(shown.entity().getItem(), stack)) {
            shown.entity().setItem(stack.copy());
            shown.sendData(this.player);
        }
        shown.move(position, List.of(this.player));
    }

    /**
     * Implemented by every {@link ServerPlayer} to keep the items that are shown to them.
     */
    public interface Owner {
        /**
         * Gets the items that are shown to this player.
         *
         * @return the display
         */
        ItemHolderDisplay hydraulic$items();
    }
}
