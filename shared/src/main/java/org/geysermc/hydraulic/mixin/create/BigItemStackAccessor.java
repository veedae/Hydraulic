package org.geysermc.hydraulic.mixin.create;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.logistics.BigItemStack",
        "com.zurrtum.create.content.logistics.BigItemStack"
}, remap = false)
public interface BigItemStackAccessor {
    @Accessor("stack")
    ItemStack hydraulic$getStack();

    @Accessor("count")
    int hydraulic$getCount();
}
