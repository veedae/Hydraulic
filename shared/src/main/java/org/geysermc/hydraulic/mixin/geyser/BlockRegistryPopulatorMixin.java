package org.geysermc.hydraulic.mixin.geyser;

import org.cloudburstmc.protocol.bedrock.data.BlockPropertyData;
import org.geysermc.geyser.registry.BlockRegistries;
import org.geysermc.geyser.registry.populator.BlockRegistryPopulator;
import org.geysermc.geyser.registry.type.GeyserBedrockBlock;
import org.geysermc.hydraulic.block.BlockCopies;
import org.geysermc.hydraulic.block.BlockDefinitions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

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

    @ModifyArg(
        method = "registerBedrockBlocks",
        at = @At(
            value = "INVOKE",
            target = "Lorg/geysermc/geyser/registry/type/BlockMappings$BlockMappingsBuilder;blockProperties(Ljava/util/List;)Lorg/geysermc/geyser/registry/type/BlockMappings$BlockMappingsBuilder;"
        )
    )
    private static List<BlockPropertyData> sortDefinitions(List<BlockPropertyData> blocks) {
        return BlockDefinitions.sort(blocks);
    }

    /**
     * The definitions are almost the same for every Bedrock version, so it's enough to check one
     */
    @Inject(method = "registerBedrockBlocks", at = @At("TAIL"))
    private static void checkSize(CallbackInfo ci) {
        BlockDefinitions.checkSize(BlockRegistries.BLOCKS.get().values().iterator().next().getBlockProperties());
    }
}
