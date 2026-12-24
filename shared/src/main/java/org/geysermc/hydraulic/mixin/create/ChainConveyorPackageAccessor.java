package org.geysermc.hydraulic.mixin.create;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorPackage",
        "com.zurrtum.create.content.kinetics.chainConveyor.ChainConveyorPackage"
}, remap = false)
public interface ChainConveyorPackageAccessor {
    @Accessor("item")
    ItemStack hydraulic$getItem();

    @Accessor("worldPosition")
    @Nullable
    Vec3 hydraulic$getWorldPosition();
}
