package org.geysermc.hydraulic.mixin.create;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = {
        "com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour",
        "com.zurrtum.create.foundation.blockEntity.behaviour.scrollValue.ServerScrollOptionBehaviour"
}, remap = false)
public interface ScrollOptionBehaviourAccessor {
    @Accessor("options")
    Enum<?>[] hydraulic$getOptions();
}
