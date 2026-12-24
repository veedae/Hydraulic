package org.geysermc.hydraulic.mixin.create;

import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.contraptions.AssemblyException",
        "com.zurrtum.create.content.contraptions.AssemblyException"
}, remap = false)
public interface AssemblyExceptionAccessor {
    @Accessor("component")
    Component hydraulic$getComponent();
}
