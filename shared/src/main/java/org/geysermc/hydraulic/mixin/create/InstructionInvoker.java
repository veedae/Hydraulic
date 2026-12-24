package org.geysermc.hydraulic.mixin.create;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Vector;

@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.kinetics.transmission.sequencer.Instruction",
        "com.zurrtum.create.content.kinetics.transmission.sequencer.Instruction"
}, remap = false)
public interface InstructionInvoker {
    @Invoker("serialize")
    CompoundTag hydraulic$serialize();

    @Invoker("deserializeAll")
    static Vector<?> hydraulic$deserializeAll(ListTag instructions) {
        throw new AssertionError();
    }
}
