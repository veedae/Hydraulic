package org.geysermc.hydraulic.mixin.create;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.geysermc.hydraulic.api.ItemHolder;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Map;

/**
 * Shows a package that lies in the world.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.logistics.box.PackageEntity",
        "com.zurrtum.create.content.logistics.box.PackageEntity"
}, remap = false)
public abstract class PackageEntityMixin implements ItemHolder {
    @Shadow
    public ItemStack box;

    @Override
    @NotNull
    public Map<ItemStack, Vec3> shownItems() {
        return Map.of(this.box, ((Entity) (Object) this).position());
    }
}
