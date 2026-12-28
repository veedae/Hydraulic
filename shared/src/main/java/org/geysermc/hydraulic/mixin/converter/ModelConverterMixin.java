package org.geysermc.hydraulic.mixin.converter;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.geysermc.hydraulic.item.ItemTransforms;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.Geometry;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.geometry.Bones;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.geometry.bones.Cubes;
import org.geysermc.pack.converter.type.model.ModelConverter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.ElementRotation;
import team.unnamed.creative.model.Model;

import java.util.List;

@Mixin(value = ModelConverter.class, remap = false)
public class ModelConverterMixin {
    /**
     * PackConverter only converts one axis, while elements can be rotated on all of them.
     */
    @WrapOperation(
            method = "convert(Lteam/unnamed/creative/model/Model;Lorg/geysermc/pack/converter/pipeline/ConversionContext;)Lorg/geysermc/pack/converter/type/model/BedrockModel;",
            at = @At(value = "INVOKE", target = "Lorg/geysermc/pack/bedrock/resource/models/entity/modelentity/geometry/bones/Cubes;rotation([F)V")
    )
    private void convertAllAxes(Cubes instance, float[] rotation, Operation<Void> original, @Local ElementRotation elementRotation) {
        Vector3Float angles = elementRotation.rotation();
        original.call(instance, new float[] { -angles.x(), -angles.y(), angles.z() });
    }

    /**
     * PackConverter doesn't convert how models are shown as items.
     */
    @WrapOperation(
            method = "convert(Lteam/unnamed/creative/model/Model;Lorg/geysermc/pack/converter/pipeline/ConversionContext;)Lorg/geysermc/pack/converter/type/model/BedrockModel;",
            at = @At(value = "INVOKE", target = "Lorg/geysermc/pack/bedrock/resource/models/entity/modelentity/Geometry;bones(Ljava/util/List;)V")
    )
    private void convertDisplay(Geometry instance, List<Bones> bones, Operation<Void> original, @Local(argsOnly = true) Model model) {
        original.call(instance, bones);
        instance.itemDisplayTransforms(new ItemTransforms(model.display()));
    }
}
