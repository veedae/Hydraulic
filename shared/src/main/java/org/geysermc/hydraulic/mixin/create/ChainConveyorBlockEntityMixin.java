package org.geysermc.hydraulic.mixin.create;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.geysermc.hydraulic.api.ItemHolder;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Shows the packages that hang on a chain conveyor and the chains that start there.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity",
        "com.zurrtum.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity"
}, remap = false)
public abstract class ChainConveyorBlockEntityMixin implements ItemHolder {
    // How far a package hangs below the chain
    @Unique
    private static final double HANGING_HEIGHT = 0.75;

    @Shadow
    public abstract List<ChainConveyorPackageAccessor> getLoopingPackages();

    @Shadow
    public abstract Map<BlockPos, List<ChainConveyorPackageAccessor>> getTravellingPackages();

    @Override
    @NotNull
    public Map<ItemStack, Vec3> shownItems() {
        Map<ItemStack, Vec3> items = new HashMap<>();
        this.getLoopingPackages().forEach(box -> hydraulic$add(items, box));
        this.getTravellingPackages().values().forEach(boxes -> boxes.forEach(box -> hydraulic$add(items, box)));
        return items;
    }

    @Unique
    private static void hydraulic$add(Map<ItemStack, Vec3> items, ChainConveyorPackageAccessor box) {
        Vec3 position = box.hydraulic$getWorldPosition();
        if (position != null) {
            items.put(box.hydraulic$getItem(), position.subtract(0, HANGING_HEIGHT, 0));
        }
    }
}
