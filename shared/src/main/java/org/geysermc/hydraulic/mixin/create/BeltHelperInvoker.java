package org.geysermc.hydraulic.mixin.create;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.kinetics.belt.BeltHelper",
        "com.zurrtum.create.content.kinetics.belt.BeltHelper"
}, remap = false)
public interface BeltHelperInvoker {
    @Invoker("getBeltVector")
    static Vec3 hydraulic$getBeltVector(BlockState state) {
        throw new AssertionError();
    }
}
