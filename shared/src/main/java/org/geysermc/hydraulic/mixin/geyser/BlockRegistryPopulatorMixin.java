package org.geysermc.hydraulic.mixin.geyser;

import org.geysermc.geyser.registry.populator.BlockRegistryPopulator;
import org.geysermc.geyser.registry.type.GeyserBedrockBlock;
import org.geysermc.hydraulic.block.BlockCopies;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = BlockRegistryPopulator.class, remap = false)
public class BlockRegistryPopulatorMixin {
    /**
     * Geyser's API can't show the block of a mod as a vanilla block
     */
    @ModifyArg(
        method = "registerBedrockBlocks",
        at = @At(
            value = "INVOKE",
            target = "Lorg/geysermc/geyser/registry/type/BlockMappings$BlockMappingsBuilder;javaToBedrockBlocks([Lorg/geysermc/geyser/registry/type/GeyserBedrockBlock;)Lorg/geysermc/geyser/registry/type/BlockMappings$BlockMappingsBuilder;"
        )
    )
    private static GeyserBedrockBlock[] showCopies(GeyserBedrockBlock[] blocks) {
        return BlockCopies.show(blocks);
    }

    @ModifyArg(
        method = "registerBedrockBlocks",
        at = @At(
            value = "INVOKE",
            target = "Lorg/geysermc/geyser/registry/type/BlockMappings$BlockMappingsBuilder;javaToVanillaBedrockBlocks([Lorg/geysermc/geyser/registry/type/GeyserBedrockBlock;)Lorg/geysermc/geyser/registry/type/BlockMappings$BlockMappingsBuilder;"
        )
    )
    private static GeyserBedrockBlock[] showVanillaCopies(GeyserBedrockBlock[] blocks) {
        return BlockCopies.show(blocks);
    }
}
