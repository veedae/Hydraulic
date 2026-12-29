package org.geysermc.hydraulic.mixin.geyser;

import org.geysermc.geyser.entity.type.Entity;
import org.geysermc.geyser.util.EntityUtils;
import org.geysermc.hydraulic.entity.CustomEntityTypes;
import org.geysermc.hydraulic.entity.runtime.RiderSeats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityUtils.class, remap = false)
public class EntityUtilsMixin {

    @Inject(method = "updateMountOffset", at = @At("RETURN"))
    private static void hydraulic$seatRider(Entity passenger, Entity mount, boolean rider, boolean riding, int index, int passengers, CallbackInfo ci) {
        if (riding && (CustomEntityTypes.isCustomEntity(passenger) || CustomEntityTypes.isCustomEntity(mount))) {
            RiderSeats.update(passenger, mount);
        }
    }
}
