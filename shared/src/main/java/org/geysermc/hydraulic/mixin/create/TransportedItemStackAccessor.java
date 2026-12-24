package org.geysermc.hydraulic.mixin.create;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack",
        "com.zurrtum.create.content.kinetics.belt.transport.TransportedItemStack"
}, remap = false)
public interface TransportedItemStackAccessor {
    @Accessor("stack")
    ItemStack hydraulic$getStack();

    @Accessor("beltPosition")
    float hydraulic$getBeltPosition();

    @Accessor("sideOffset")
    float hydraulic$getSideOffset();
}
