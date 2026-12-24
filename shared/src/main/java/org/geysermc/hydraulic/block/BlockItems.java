package org.geysermc.hydraulic.block;

import com.mojang.serialization.DynamicOps;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.geysermc.hydraulic.HydraulicImpl;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Finds the items that the Java client draws in a modded block. They have to be in what the server sends to the client
 * about the block, so this works without knowing the mod.
 */
public final class BlockItems {
    private static final Vec3 CENTER = new Vec3(0.5, 0.5, 0.5);
    private static final double SPREAD = 0.25;
    private static final int MAX_ITEMS = 9;

    private static final Set<String> DRAWN = ConcurrentHashMap.newKeySet();

    private BlockItems() {
    }

    /**
     * Adds block entities whose renderers draw items.
     *
     * @param blockEntities the names of the block entities' classes
     */
    static void addDrawn(@NotNull Collection<String> blockEntities) {
        DRAWN.addAll(blockEntities);
    }

    /**
     * Gets whether the Java client draws items in a block.
     *
     * @param blockEntity the block entity
     * @return whether its renderer, or the one of a class it extends, draws items
     */
    public static boolean isDrawn(@NotNull BlockEntity blockEntity) {
        for (Class<?> type = blockEntity.getClass(); type != BlockEntity.class; type = type.getSuperclass()) {
            if (DRAWN.contains(type.getName())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Finds the items in a block.
     *
     * @param blockEntity the block entity
     * @param tag what the server sent about it
     * @return the items, by where they are in the world
     */
    @NotNull
    public static Map<ItemStack, Vec3> find(@NotNull BlockEntity blockEntity, @NotNull CompoundTag tag) {
        Level level = blockEntity.getLevel();
        BlockState state = blockEntity.getBlockState();
        DynamicOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Map<ItemStack, Vec3> items = new HashMap<>();

        Map<String, Vec3> places = HydraulicImpl.instance().compat().items(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        if (places == null) {
            List<ItemStack> found = new ArrayList<>();
            // The tag can have the ID of the block, which looks like an item
            tag.values().forEach(value -> collect(value, ops, found));
            // Some blocks keep the item they were placed with
            found.removeIf(stack -> stack.is(state.getBlock().asItem()));
            items.putAll(spread(found, top(state.getShape(level, blockEntity.getBlockPos()))));
        } else {
            places.forEach((name, place) -> {
                List<ItemStack> found = new ArrayList<>();
                collect(tag.get(name), ops, found);
                items.putAll(spread(found, turn(place, state)));
            });
        }

        Vec3 corner = Vec3.atLowerCornerOf(blockEntity.getBlockPos());
        items.replaceAll((stack, position) -> position.add(corner));
        return items;
    }

    static void collect(Tag tag, DynamicOps<Tag> ops, List<ItemStack> items) {
        switch (tag) {
            case ListTag list -> list.forEach(value -> collect(value, ops, items));
            case CompoundTag compound -> ItemStack.CODEC.parse(ops, compound).result().ifPresentOrElse(
                    items::add, () -> compound.values().forEach(value -> collect(value, ops, items))
            );
            case null, default -> {
            }
        }
    }

    // A block that has more than one item usually has them next to each other
    static Map<ItemStack, Vec3> spread(List<ItemStack> items, Vec3 center) {
        int count = Math.min(items.size(), MAX_ITEMS);
        Map<ItemStack, Vec3> positions = new HashMap<>();
        for (int i = 0; i < count; i++) {
            Vec3 offset = count == 1 ? Vec3.ZERO : new Vec3(SPREAD, 0, 0).yRot((float) (2 * Math.PI * i / count));
            positions.put(items.get(i), center.add(offset));
        }
        return positions;
    }

    private static Vec3 top(VoxelShape shape) {
        AABB bounds = shape.isEmpty() ? new AABB(Vec3.ZERO, new Vec3(1, 1, 1)) : shape.bounds();
        return bounds.getCenter().with(Direction.Axis.Y, bounds.maxY);
    }

    // Compat folders describe blocks that face north
    static Vec3 turn(Vec3 position, BlockState state) {
        if (!state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return position;
        }
        float turned = Direction.NORTH.toYRot() - state.getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot();
        return position.subtract(CENTER).yRot((float) Math.toRadians(turned)).add(CENTER);
    }
}
