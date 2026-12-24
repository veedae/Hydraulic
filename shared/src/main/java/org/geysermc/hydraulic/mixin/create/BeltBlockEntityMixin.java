package org.geysermc.hydraulic.mixin.create;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.geysermc.hydraulic.api.ItemHolder;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

/**
 * Shows the items on belts. The first block of a belt, its controller, has all of them.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.kinetics.belt.BeltBlockEntity",
        "com.zurrtum.create.content.kinetics.belt.BeltBlockEntity"
}, remap = false)
public abstract class BeltBlockEntityMixin implements ItemHolder {
    @Unique
    private static final double HEIGHT_ABOVE_CENTER = 0.3125;

    @Unique
    private BeltInventoryAccessor hydraulic$inventory;

    @Shadow
    public int beltLength;

    @Shadow
    public abstract boolean isController();

    @Shadow
    public abstract Direction getBeltFacing();

    @Inject(method = "getInventory", at = @At("RETURN"))
    private void hydraulic$rememberInventory(CallbackInfoReturnable<?> cir) {
        this.hydraulic$inventory = (BeltInventoryAccessor) cir.getReturnValue();
    }

    @Override
    @NotNull
    public Map<ItemStack, Vec3> shownItems() {
        Map<ItemStack, Vec3> items = new HashMap<>();
        if (this.hydraulic$inventory != null && this.isController()) {
            this.hydraulic$inventory.hydraulic$getItems().forEach(item -> items.put(item.hydraulic$getStack(), this.hydraulic$position(item)));
        }
        return items;
    }

    @Unique
    private Vec3 hydraulic$position(TransportedItemStackAccessor item) {
        BlockEntity belt = (BlockEntity) (Object) this;
        Vec3 direction = BeltHelperInvoker.hydraulic$getBeltVector(belt.getBlockState());
        double distance = item.hydraulic$getBeltPosition() - 0.5;
        // The first and last half block of a slope are flat
        double height = direction.y() * Mth.clamp(distance, 0, this.beltLength - 1);
        boolean alongZ = this.getBeltFacing().getAxis() == Direction.Axis.Z;
        double side = item.hydraulic$getSideOffset();
        return Vec3.atCenterOf(belt.getBlockPos())
                .add(direction.x() * distance, height + HEIGHT_ABOVE_CENTER, direction.z() * distance)
                .add(alongZ ? side : 0, 0, alongZ ? 0 : -side);
    }
}
