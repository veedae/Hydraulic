package org.geysermc.hydraulic.pack;

import net.kyori.adventure.key.Key;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.geysermc.pack.converter.type.model.ModelStitcher;
import org.geysermc.pack.converter.type.texture.TextureConverter;
import org.geysermc.pack.converter.util.JsonMappings;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.ResourcePack;
import team.unnamed.creative.blockstate.BlockState;
import team.unnamed.creative.equipment.Equipment;
import team.unnamed.creative.item.Item;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.texture.Texture;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The assets of every mod and vanilla, as mods often use ones from others.
 */
public final class ModAssets implements ModelStitcher.Provider {
    private static final String TEXTURES_DIRECTORY = "textures/";

    private final Map<Key, BlockState> blockStates = new HashMap<>();
    private final Map<Key, Item> items = new HashMap<>();
    private final Map<Key, Equipment> equipment = new HashMap<>();
    private final Map<Key, Model> models = new HashMap<>();
    private final Map<Key, Texture> textures = new HashMap<>();
    // Only has the textures that are from a mod
    private final Map<Key, ModInfo> textureOwners = new HashMap<>();
    private final RenamedSprites renamedSprites = new RenamedSprites();

    /**
     * @param mods the mods. If multiple have the same asset, the last one is used, like on Java.
     * @param modPacks the packs of each mod, by mod id. A mod has multiple if it has multiple roots.
     * @param vanillaPack the vanilla pack, which is used for anything that isn't in a mod
     */
    public ModAssets(@NotNull Collection<ModInfo> mods, @NotNull Map<String, List<ResourcePack>> modPacks, @NotNull ResourcePack vanillaPack) {
        for (ModInfo mod : List.copyOf(mods).reversed()) {
            for (ResourcePack pack : modPacks.get(mod.id())) {
                add(pack);
                pack.textures().forEach(texture -> this.textureOwners.putIfAbsent(texture.key(), mod));
            }
        }

        add(vanillaPack);
    }

    /**
     * Adds the assets of a pack, except for ones that already exist.
     *
     * @param pack the pack
     */
    void add(@NotNull ResourcePack pack) {
        pack.blockStates().forEach(blockState -> this.blockStates.putIfAbsent(blockState.key(), blockState));
        pack.items().forEach(item -> this.items.putIfAbsent(item.key(), item));
        pack.equipment().forEach(equipment -> this.equipment.putIfAbsent(equipment.key(), equipment));
        pack.models().forEach(model -> this.models.putIfAbsent(model.key(), model));
        pack.textures().forEach(texture -> this.textures.putIfAbsent(texture.key(), texture));
        pack.atlases().forEach(this.renamedSprites::add);
    }

    /**
     * Adds the assets of a pack, which replace ones that already exist.
     *
     * @param pack the pack
     */
    void replace(@NotNull ResourcePack pack) {
        pack.blockStates().forEach(blockState -> this.blockStates.put(blockState.key(), blockState));
        pack.items().forEach(item -> this.items.put(item.key(), item));
        pack.equipment().forEach(equipment -> this.equipment.put(equipment.key(), equipment));
        pack.models().forEach(model -> this.models.put(model.key(), model));
        pack.textures().forEach(texture -> this.textures.put(texture.key(), texture));
        pack.atlases().forEach(this.renamedSprites::add);
    }

    /**
     * Gets a blockstate file.
     *
     * @param key the key of the block
     * @return the blockstate file, or null if it doesn't exist
     */
    @Nullable
    public BlockState blockState(@NotNull Key key) {
        return this.blockStates.get(key);
    }

    /**
     * Gets an item definition.
     *
     * @param key the key of the item definition
     * @return the item definition, or null if it doesn't exist
     */
    @Nullable
    public Item item(@NotNull Key key) {
        return this.items.get(Key.key(key.asString()));
    }

    /**
     * Gets the textures that are shown for equipment while it's worn.
     *
     * @param key the key of the equipment asset
     * @return the equipment, or null if it doesn't exist
     */
    @Nullable
    public Equipment equipment(@NotNull Key key) {
        return this.equipment.get(Key.key(key.asString()));
    }

    @Override
    @Nullable
    public Model model(@NotNull Key key) {
        return this.models.get(key);
    }

    /**
     * Gets all models.
     *
     * @return the models
     */
    @NotNull
    public Collection<Model> models() {
        return Collections.unmodifiableCollection(this.models.values());
    }

    /**
     * Gets the locations of all textures.
     *
     * @return the locations, as used in code
     */
    @NotNull
    public Set<String> textures() {
        return this.textures.keySet().stream()
                .map(key -> key.namespace() + ":" + TEXTURES_DIRECTORY + key.value())
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Gets a texture.
     *
     * @param key the key of the texture, as used in models
     * @return the texture, or null if it doesn't exist
     */
    @Nullable
    public Texture texture(@NotNull Key key) {
        return this.textures.get(textureFile(this.renamedSprites.original(key, this::hasTexture)));
    }

    /**
     * Gets the mod that a texture is from.
     *
     * @param key the key of the texture, as used in models
     * @return the mod, or null if it is from vanilla or doesn't exist
     */
    @Nullable
    public ModInfo textureOwner(@NotNull Key key) {
        return this.textureOwners.get(textureFile(this.renamedSprites.original(key, this::hasTexture)));
    }

    /**
     * Gets where a texture is on Bedrock. Textures from a mod are put there by PackConverter, in the pack of that mod.
     *
     * @param key the key of the texture, as used in models
     * @return the path, without the extension
     */
    @NotNull
    public String bedrockPath(@NotNull Key key) {
        Key original = this.renamedSprites.original(key, this::hasTexture);
        ModInfo owner = textureOwner(original);
        String path = original.namespace().equals(Key.MINECRAFT_NAMESPACE) ? JsonMappings.getMapping("textures").map(original.value()).getFirst() : original.value();

        int rootEnd = path.indexOf('/');
        String root = path.substring(0, Math.max(rootEnd, 0));
        return TEXTURES_DIRECTORY
                + (root.isEmpty() ? "" : TextureConverter.DIRECTORY_LOCATIONS.getOrDefault(root, root) + "/")
                + (owner == null ? "" : owner.namespace() + "/")
                + path.substring(rootEnd + 1);
    }

    private boolean hasTexture(Key key) {
        return this.textures.containsKey(textureFile(key));
    }

    private static Key textureFile(Key key) {
        return Key.key(key.namespace(), key.value() + ".png");
    }
}
