package org.geysermc.hydraulic.mixin.creative;

import org.geysermc.hydraulic.block.obj.ExtendedModel;
import org.geysermc.hydraulic.block.obj.ObjReference;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(targets = "team.unnamed.creative.model.ModelImpl", remap = false)
public class ModelMixin implements ExtendedModel {
    @Unique
    @Nullable
    private ObjReference hydraulic$obj;

    @Override
    @Nullable
    public ObjReference hydraulic$obj() {
        return this.hydraulic$obj;
    }

    @Override
    public void hydraulic$setObj(@Nullable ObjReference obj) {
        this.hydraulic$obj = obj;
    }
}
