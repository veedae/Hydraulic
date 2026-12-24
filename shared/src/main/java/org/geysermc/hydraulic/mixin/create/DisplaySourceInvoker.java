package org.geysermc.hydraulic.mixin.create;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

@Pseudo
@Mixin(targets = {
        "com.simibubi.create.api.behaviour.display.DisplaySource",
        "com.zurrtum.create.api.behaviour.display.DisplaySource"
}, remap = false)
public interface DisplaySourceInvoker {
    @Invoker("getId")
    Identifier hydraulic$getId();

    @Invoker("getName")
    Component hydraulic$getName();

    @Invoker("getAll")
    static List<?> hydraulic$getAll(LevelAccessor level, BlockPos pos) {
        throw new AssertionError();
    }
}
