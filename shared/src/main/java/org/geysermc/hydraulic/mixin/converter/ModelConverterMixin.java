package org.geysermc.hydraulic.mixin.converter;

import com.llamalad7.mixinextras.sugar.Local;
import org.geysermc.pack.converter.type.model.ModelConverter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.ElementRotation;

@Mixin(value = ModelConverter.class, remap = false)
public class ModelConverterMixin {
    /**
     * The converter only reads the first axis, while elements can be rotated on all of them
     */
    @ModifyArg(
            method = "convert(Lteam/unnamed/creative/model/Model;Lorg/geysermc/pack/converter/pipeline/ConversionContext;)Lorg/geysermc/pack/converter/type/model/BedrockModel;",
            at = @At(value = "INVOKE", target = "Lorg/geysermc/pack/bedrock/resource/models/entity/modelentity/geometry/bones/Cubes;rotation([F)V")
    )
    private float[] rotateOnAllAxes(float[] rotation, @Local ElementRotation elementRotation) {
        Vector3Float angles = elementRotation.rotation();
        return new float[] { -angles.x(), -angles.y(), angles.z() };
    }
}
