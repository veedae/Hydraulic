package org.geysermc.hydraulic.block;

import net.kyori.adventure.key.Key;
import org.geysermc.hydraulic.Constants;
import org.geysermc.hydraulic.pack.ModAssets;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.geysermc.pack.bedrock.resource.BedrockResourcePack;
import org.geysermc.pack.bedrock.resource.textures.FlipbookTexture;
import org.geysermc.pack.bedrock.resource.textures.terraintexture.texturedata.textures.Variations;
import org.geysermc.pack.converter.type.texture.TextureConverter;
import org.geysermc.pack.converter.util.JsonMappings;
import org.jetbrains.annotations.NotNull;
import team.unnamed.creative.metadata.animation.AnimationFrame;
import team.unnamed.creative.metadata.animation.AnimationMeta;
import team.unnamed.creative.texture.Texture;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * The textures that the blocks of a mod use. Every pack lists all of the textures it needs,
 * even if they are from vanilla or another mod, so it doesn't depend on what those have in their atlas.
 */
public final class TerrainAtlas {
    /**
     * The id that is used for textures that don't exist, which Bedrock shows its own missing texture for.
     */
    public static final String MISSING = Constants.MOD_ID + ":missing";

    private final ModAssets assets;

    // Atlas id -> texture
    private final Map<String, Key> textures = new HashMap<>();
    // Atlas id -> the textures to pick between
    private final Map<String, List<WeightedTexture>> variations = new HashMap<>();

    public TerrainAtlas(@NotNull ModAssets assets) {
        this.assets = assets;
    }

    /**
     * Adds a texture to the atlas.
     *
     * @param texture the key of the texture, as used in models
     * @return the id of the texture in the atlas
     */
    @NotNull
    public String add(@NotNull Key texture) {
        // The vanilla pack doesn't have every texture, but all of them exist on Bedrock
        if (this.assets.texture(texture) == null && !texture.namespace().equals(Key.MINECRAFT_NAMESPACE)) {
            return MISSING;
        }

        String id = id(texture);
        this.textures.put(id, texture);
        return id;
    }

    /**
     * Adds a set of textures that one is picked from for each block position. Material instances that
     * use it need texture variation enabled, otherwise the client always uses the first texture.
     *
     * @param textures the textures
     * @return the id of the set in the atlas
     */
    @NotNull
    public String addVariations(@NotNull List<WeightedTexture> textures) {
        String id = id(textures.getFirst().texture()) + "_variations_" + Integer.toHexString(textures.hashCode());
        this.variations.put(id, textures);
        return id;
    }

    /**
     * Adds everything in the atlas to a pack.
     *
     * @param pack the Bedrock pack
     */
    public void addTo(@NotNull BedrockResourcePack pack) {
        this.textures.forEach((id, key) -> {
            pack.addBlockTexture(id, path(key));

            Texture texture = this.assets.texture(key);
            AnimationMeta animation = texture == null || !texture.hasMetadata() ? null : texture.meta().meta(AnimationMeta.class);
            if (animation != null) {
                pack.addFlipbookTexture(id, path(key), animation.frameTime());
                setFrames(pack.flipbookTextures().get(id), animation);
            }
        });

        this.variations.forEach((id, textures) -> pack.addBlockTexture(id, textures.stream().map(texture -> {
            Variations variation = new Variations();
            variation.path(path(texture.texture()));
            variation.weight(texture.weight());
            return variation;
        }).toList()));
    }

    private static void setFrames(FlipbookTexture flipbook, AnimationMeta animation) {
        flipbook.blendFrames(animation.interpolate());
        if (animation.frames().isEmpty()) {
            return;
        }

        // Every frame takes the same time on Bedrock, so frames that take longer are repeated
        int ticksPerFrame = animation.frames().stream()
                .mapToInt(frame -> frameTime(frame, animation))
                .reduce(0, TerrainAtlas::greatestCommonDivisor);
        flipbook.ticksPerFrame(ticksPerFrame);
        flipbook.frames(animation.frames().stream()
                .flatMapToInt(frame -> IntStream.generate(frame::index).limit(frameTime(frame, animation) / ticksPerFrame))
                .toArray());
    }

    private static int frameTime(AnimationFrame frame, AnimationMeta animation) {
        return Math.max(1, frame.frameTime() == AnimationFrame.DELEGATE_FRAME_TIME ? animation.frameTime() : frame.frameTime());
    }

    private static int greatestCommonDivisor(int a, int b) {
        return b == 0 ? a : greatestCommonDivisor(b, a % b);
    }

    private String id(Key texture) {
        ModInfo owner = this.assets.textureOwner(texture);
        if (owner == null) {
            return Constants.MOD_ID + ":" + bedrockPath(texture);
        }

        // Mods can also add textures to the vanilla namespace, or replace ones from it
        String namespace = texture.namespace().equals(Key.MINECRAFT_NAMESPACE) ? owner.id() : texture.namespace();
        String path = texture.value();
        return namespace + ":" + (path.startsWith("block/") ? path.substring("block/".length()) : path);
    }

    /**
     * Gets where a texture is on Bedrock. Textures from a mod are put there by PackConverter.
     */
    private String path(Key texture) {
        ModInfo owner = this.assets.textureOwner(texture);
        String path = texture.namespace().equals(Key.MINECRAFT_NAMESPACE) ? bedrockPath(texture) : texture.value();

        int rootEnd = path.indexOf('/');
        String root = path.substring(0, Math.max(rootEnd, 0));
        return "textures/"
                + (root.isEmpty() ? "" : TextureConverter.DIRECTORY_LOCATIONS.getOrDefault(root, root) + "/")
                + (owner == null ? "" : owner.namespace() + "/")
                + path.substring(rootEnd + 1);
    }

    private static String bedrockPath(Key texture) {
        return JsonMappings.getMapping("textures").map(texture.value()).getFirst();
    }

    /**
     * A texture in a set of variations.
     *
     * @param texture the key of the texture, as used in models
     * @param weight how likely it is to be picked
     */
    public record WeightedTexture(@NotNull Key texture, int weight) {
    }
}
