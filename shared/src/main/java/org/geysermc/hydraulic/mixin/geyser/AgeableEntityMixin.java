package org.geysermc.hydraulic.mixin.geyser;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.geysermc.geyser.entity.type.Entity;
import org.geysermc.geyser.entity.type.living.AgeableEntity;
import org.geysermc.hydraulic.entity.CustomEntityTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps Geyser from shrinking the babies of custom entities. Bedrock's babies are scaled down adults, while Java's
 * have a model of their own, which already has the right size.
 */
@Mixin(value = AgeableEntity.class, remap = false)
public class AgeableEntityMixin {

    @ModifyExpressionValue(method = "setBaby", at = @At(value = "INVOKE", target = "Lorg/geysermc/geyser/entity/type/living/AgeableEntity;getBabySize()F", ordinal = 0))
    private float hydraulic$keepSize(float size) {
        return CustomEntityTypes.isCustomEntity((Entity) (Object) this) ? 1 : size;
    }
}
