package org.geysermc.hydraulic.mixin.create;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.contraptions.Contraption",
        "com.zurrtum.create.content.contraptions.Contraption"
}, remap = false)
public interface ContraptionAccessor {
    @Accessor("blocks")
    Map<BlockPos, StructureTemplate.StructureBlockInfo> hydraulic$getBlocks();

    @Accessor("interactors")
    Map<BlockPos, ?> hydraulic$getInteractors();

    @Accessor("seats")
    List<BlockPos> hydraulic$getSeats();

    @Invoker("getSeatOf")
    BlockPos hydraulic$getSeatOf(UUID passenger);
}
