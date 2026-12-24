package org.geysermc.hydraulic.mixin.create;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.contraptions.Contraption",
        "com.zurrtum.create.content.contraptions.Contraption"
}, remap = false)
public interface ContraptionAccessor {
    @Accessor("blocks")
    Map<BlockPos, StructureTemplate.StructureBlockInfo> hydraulic$getBlocks();
}
