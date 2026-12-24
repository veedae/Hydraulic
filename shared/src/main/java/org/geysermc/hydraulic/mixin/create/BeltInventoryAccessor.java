package org.geysermc.hydraulic.mixin.create;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.kinetics.belt.transport.BeltInventory",
        "com.zurrtum.create.content.kinetics.belt.transport.BeltInventory"
}, remap = false)
public interface BeltInventoryAccessor {
    @Accessor("items")
    List<TransportedItemStackAccessor> hydraulic$getItems();
}
