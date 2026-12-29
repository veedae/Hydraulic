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

import java.lang.reflect.Method;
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
    private final Map<Class<?>, Set<BlockEntityType<?>>> types = new HashMap<>();

    BlockEntityTypes() {
        BuiltInRegistries.BLOCK.stream()
                .filter(block -> block instanceof EntityBlock && !BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(Identifier.DEFAULT_NAMESPACE))
                .forEach(block -> {
                    try {
                        BlockEntity entity = ((EntityBlock) block).newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
                        if (entity != null) {
                            this.types.computeIfAbsent(entity.getClass(), _ -> new HashSet<>()).add(entity.getType());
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
        Set<BlockEntityType<?>> created = new HashSet<>();
        Values.find(value, inner -> {
            if (inner instanceof Value.Lambda lambda) {
                String name = Values.created(lambda);
                this.types.forEach((type, types) -> {
                    if (type.getName().equals(name)) {
                        created.addAll(types);
                    }
                });
            }
            return !created.isEmpty();
        });
        Identifier named = created.size() == 1 ? null : RegistryUtil.namedId(BuiltInRegistries.BLOCK_ENTITY_TYPE, value);
        return named == null ? created : Set.of(BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(named));
    }

    /**
     * Finds the types that a renderer is made for, including those of block entities that extend others.
     *
     * @param renderer the class of the renderer
     * @return the types, which are none if they can't be found
     */
    @NotNull
    Set<BlockEntityType<?>> find(@NotNull Class<?> renderer) {
        Set<BlockEntityType<?>> found = new HashSet<>();
        for (Method method : renderer.getMethods()) {
            // Ignores what is made for anything, like the methods that generics add
            if (method.getName().equals(EXTRACT_RENDER_STATE) && this.types.containsKey(method.getParameterTypes()[0])) {
                this.types.forEach((type, types) -> {
                    if (method.getParameterTypes()[0].isAssignableFrom(type)) {
                        found.addAll(types);
                    }
                });
            }
        }
        return found;
    }
}
