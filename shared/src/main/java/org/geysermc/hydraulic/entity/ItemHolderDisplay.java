package org.geysermc.hydraulic.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.hydraulic.api.ItemHolder;
import org.jetbrains.annotations.NotNull;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shows the items of every {@link ItemHolder} around a Bedrock player, with an item that doesn't fall for each of them.
 * They only exist for the player, not in the world.
 */
public final class ItemHolderDisplay {
    private static final int CHUNK_RADIUS = 2;
    private static final int MAX_ITEMS = 256;
    private static final int TICKS_BETWEEN_UPDATES = 2;

    private final ServerPlayer player;
    private final Map<ItemStack, ShownEntity<ItemEntity>> items = new IdentityHashMap<>();

    public ItemHolderDisplay(@NotNull ServerPlayer player) {
        this.player = player;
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
                    if (blockEntity instanceof ItemHolder holder) {
                        itemsAround.putAll(holder.shownItems());
                    }
                }
            }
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
}
