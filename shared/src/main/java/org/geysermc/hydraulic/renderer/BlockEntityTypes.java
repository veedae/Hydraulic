package org.geysermc.hydraulic.renderer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.entity.animation.Values;
import org.geysermc.hydraulic.util.RegistryUtil;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Works out which types of block entities a renderer is registered for.
 */
final class BlockEntityTypes {
    private static final String EXTRACT_RENDER_STATE = "extractRenderState";

    // The class of the block entities of mods -> their types
    private final Map<String, Set<BlockEntityType<?>>> types = new HashMap<>();

    BlockEntityTypes() {
        BuiltInRegistries.BLOCK.stream()
                .filter(block -> block instanceof EntityBlock && !BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(Identifier.DEFAULT_NAMESPACE))
                .forEach(block -> {
                    try {
                        BlockEntity entity = ((EntityBlock) block).newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
                        if (entity != null) {
                            this.types.computeIfAbsent(entity.getClass().getName(), _ -> new HashSet<>()).add(entity.getType());
                        }
                    } catch (RuntimeException | LinkageError _) {
                        // Can't be drawn either
                    }
                });
    }

    /**
     * Finds the types.
     *
     * @param value the type, as it's given to the renderer registration
     * @return the types, which are none if they can't be found
     */
    @NotNull
    Set<BlockEntityType<?>> find(@NotNull Value value) {
        Identifier registered = RegistryUtil.registeredId(BuiltInRegistries.BLOCK_ENTITY_TYPE, value);
        if (registered != null) {
            return Set.of(BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(registered));
        }

        // Most only have what builds the type, which knows the class of the block entities
        Value factory = Values.find(value, inner -> inner instanceof Value.Lambda lambda && this.types.containsKey(Values.created(lambda)));
        Set<BlockEntityType<?>> created = factory instanceof Value.Lambda lambda ? this.types.get(Values.created(lambda)) : Set.of();
        Identifier named = created.size() == 1 ? null : RegistryUtil.namedId(BuiltInRegistries.BLOCK_ENTITY_TYPE, value);
        return named == null ? created : Set.of(BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(named));
    }

    /**
     * Finds the types that a renderer is made for.
     *
     * @param renderer the class of the renderer
     * @return the types, which are none if they can't be found
     */
    @NotNull
    Set<BlockEntityType<?>> find(@NotNull Class<?> renderer) {
        return Arrays.stream(renderer.getMethods())
                .filter(method -> method.getName().equals(EXTRACT_RENDER_STATE))
                .map(method -> this.types.getOrDefault(method.getParameterTypes()[0].getName(), Set.of()))
                .filter(types -> !types.isEmpty())
                .findFirst()
                .orElse(Set.of());
    }
}
