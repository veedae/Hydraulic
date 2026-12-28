package org.geysermc.hydraulic.block;

import net.kyori.adventure.key.Key;
import org.geysermc.hydraulic.pack.ModAssets;
import org.jetbrains.annotations.NotNull;
import team.unnamed.creative.blockstate.Variant;
import team.unnamed.creative.metadata.animation.AnimationMeta;
import team.unnamed.creative.model.ModelTexture;
import team.unnamed.creative.texture.Texture;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * Turns weighted blockstate variants that only differ in textures into Bedrock texture variations,
 * which pick a texture per block position.
 * <p>
 * Bedrock can only vary the texture, not the geometry, so variants that differ in rotation or geometry
 * keep using only one of them.
 *
 * @see <a href="https://wiki.bedrock.dev/blocks/block-texture-variation">Block Texture Variation</a>
 */
public final class TextureVariations {
    /**
     * Adds the texture variations for weighted variants to an atlas, if they can be expressed as them.
     *
     * @param variants the variants
     * @param models gets the model of a variant
     * @param assets the assets to get textures from
     * @param atlas the atlas to add the variations to
     * @return the atlas ids of the variations, by texture slot
     */
    @NotNull
    public static Map<String, String> collect(@NotNull List<Variant> variants, @NotNull Function<Key, BlockModel> models,
                                              @NotNull ModAssets assets, @NotNull TerrainAtlas atlas) {
        if (variants.size() < 2 || !onlyTexturesDiffer(variants, models)) {
            return Map.of();
        }

        // Work out every slot first, so nothing is added if one of them can't use variations
        Map<String, List<TerrainAtlas.WeightedTexture>> slotTextures = new HashMap<>();
        for (String slot : models.apply(variants.getFirst().model()).textures().keySet()) {
            List<ModelTexture> textures = variants.stream().map(variant -> models.apply(variant.model()).texture(slot)).toList();
            if (textures.stream().distinct().count() == 1) {
                continue; // Same texture in every variant
            }

            if (!textures.stream().allMatch(texture -> canVary(texture, assets))) {
                return Map.of();
            }

            slotTextures.put(slot, IntStream.range(0, textures.size())
                    .mapToObj(i -> new TerrainAtlas.WeightedTexture(textures.get(i).key(), variants.get(i).weight()))
                    .toList());
        }

        Map<String, String> slots = new HashMap<>();
        slotTextures.forEach((slot, textures) -> slots.put(slot, atlas.addVariations(textures)));
        return slots;
    }

    private static boolean onlyTexturesDiffer(List<Variant> variants, Function<Key, BlockModel> models) {
        Variant first = variants.getFirst();
        return variants.stream().allMatch(variant -> variant.x() == first.x() && variant.y() == first.y() && variant.uvLock() == first.uvLock()
                && models.apply(variant.model()).elements().equals(models.apply(first.model()).elements()));
    }

    // Variations can't be animated
    private static boolean canVary(ModelTexture modelTexture, ModAssets assets) {
        Texture texture = modelTexture == null || modelTexture.key() == null ? null : assets.texture(modelTexture.key());
        return texture != null && (!texture.hasMetadata() || texture.meta().meta(AnimationMeta.class) == null);
    }
}
