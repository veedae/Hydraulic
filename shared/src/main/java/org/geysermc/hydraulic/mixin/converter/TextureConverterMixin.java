package org.geysermc.hydraulic.mixin.converter;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.kyori.adventure.key.Key;
import org.geysermc.hydraulic.util.ImageUtil;
import org.geysermc.pack.converter.type.texture.TextureConverter;
import org.geysermc.pack.converter.util.JsonMappings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import team.unnamed.creative.texture.Texture;

import java.awt.image.BufferedImage;
import java.util.List;

@Mixin(value = TextureConverter.class, remap = false)
public class TextureConverterMixin {
    /**
     * Only rename textures from vanilla, as mods can have their own with the same name (e.g. {@code mymod:block/stone_bricks}).
     */
    @WrapOperation(
            method = "convert(Lteam/unnamed/creative/texture/Texture;Lorg/geysermc/pack/converter/pipeline/ConversionContext;)Lorg/geysermc/pack/converter/type/texture/transformer/TransformedTexture;",
            at = @At(value = "INVOKE", target = "Lorg/geysermc/pack/converter/util/JsonMappings;map(Ljava/lang/String;)Ljava/util/List;")
    )
    private List<String> keepModdedNames(JsonMappings instance, String input, Operation<List<String>> original, @Local(argsOnly = true) Texture texture) {
        return texture.key().namespace().equals(Key.MINECRAFT_NAMESPACE) ? original.call(instance, input) : List.of(input);
    }

    /**
     * Keep the brightness of greyscale textures.
     */
    @ModifyExpressionValue(
            method = "lambda$include$0",
            at = @At(value = "INVOKE", target = "Ljavax/imageio/ImageIO;read(Ljava/io/InputStream;)Ljava/awt/image/BufferedImage;")
    )
    private static BufferedImage expandGrayscale(BufferedImage image) {
        return image == null ? null : ImageUtil.expandGrayscale(image);
    }
}
