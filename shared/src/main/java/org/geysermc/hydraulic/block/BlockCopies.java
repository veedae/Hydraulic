package org.geysermc.hydraulic.block;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.geysermc.event.subscribe.Subscribe;
import org.geysermc.geyser.api.block.custom.CustomBlockData;
import org.geysermc.geyser.api.block.custom.NonVanillaCustomBlockData;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineCustomBlocksEvent;
import org.geysermc.geyser.registry.type.GeyserBedrockBlock;
import org.geysermc.hydraulic.Constants;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Shows blocks that are a copy of another block as that block, so they don't need a definition of their own.
 * <p>
 * Mods such as Diagonal Fences name them after the block, like {@code diagonalfences:minecraft/oak_fence}, and only create
 * their block states on the client.
 */
public final class BlockCopies {
    private static final Map<Integer, Integer> ORIGINAL_STATES = new HashMap<>();

    private final Map<Block, Block> originals = new LinkedHashMap<>();

    /**
     * Adds a block if it's a copy.
     *
     * @param id the id of a block without a block state file
     * @return whether the block is a copy
     */
    public boolean add(@NotNull Identifier id) {
        Identifier original = original(id);
        if (original == null || !BuiltInRegistries.BLOCK.containsKey(original)) {
            return false;
        }

        this.originals.put(BuiltInRegistries.BLOCK.getValue(id), BuiltInRegistries.BLOCK.getValue(original));
        return true;
    }

    /**
     * Gets the id that is in the path of another id.
     *
     * @return the id, or {@code null} if there is none
     */
    @Nullable
    static Identifier original(@NotNull Identifier id) {
        String[] parts = id.getPath().split("/", 2);
        return parts.length < 2 ? null : Identifier.tryBuild(parts[0], parts[1]);
    }

    @Subscribe
    public void onDefineCustomBlocks(GeyserDefineCustomBlocksEvent event) {
        if (this.originals.isEmpty()) {
            return;
        }

        // Geyser needs a custom block for every block of a mod, which gets replaced in show
        CustomBlockData placeholder = NonVanillaCustomBlockData.builder().namespace(Constants.MOD_ID).name("copy").build();
        event.register(placeholder);
        this.originals.forEach((copy, original) -> {
            for (BlockState state : copy.getStateDefinition().getPossibleStates()) {
                ORIGINAL_STATES.put(Block.getId(state), Block.getId(original.withPropertiesOf(state)));
                event.registerOverride(BlockPackModule.javaState(state), placeholder.defaultBlockState());
            }
        });
    }

    /**
     * Replaces the Bedrock blocks of all copies by the ones of their originals.
     *
     * @param blocks the Bedrock block of each Java block state
     * @return the same array
     */
    @NotNull
    public static GeyserBedrockBlock[] show(@NotNull GeyserBedrockBlock[] blocks) {
        ORIGINAL_STATES.forEach((copy, original) -> blocks[copy] = blocks[original]);
        return blocks;
    }
}
