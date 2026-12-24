package org.geysermc.hydraulic.mixin.create;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.trains.station.GlobalStation",
        "com.zurrtum.create.content.trains.station.GlobalStation"
}, remap = false)
public interface GlobalStationAccessor {
    @Accessor("name")
    String hydraulic$getName();
}
