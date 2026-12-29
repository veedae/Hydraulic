package org.geysermc.hydraulic.mixin.creative;

import org.geysermc.hydraulic.block.ExtendedVariant;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import team.unnamed.creative.blockstate.Variant;

@Mixin(value = Variant.class, remap = false)
public class VariantMixin implements ExtendedVariant {
    @Unique
    private int hydraulic$z;

    @Unique
    private boolean hydraulic$custom;

    @Override
    public int hydraulic$z() {
        return this.hydraulic$z;
    }

    @Override
    public boolean hydraulic$isCustom() {
        return this.hydraulic$custom;
    }

    @Override
    public void hydraulic$extend(int z, boolean custom) {
        this.hydraulic$z = z;
        this.hydraulic$custom = custom;
    }
}
