package org.geysermc.hydraulic.pack;

import net.kyori.adventure.key.Key;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.geysermc.pack.converter.type.model.ModelStitcher;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.ResourcePack;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.texture.Texture;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The models and textures of every mod and vanilla, as mods often use ones from others.
 */
public final class ModAssets implements ModelStitcher.Provider {
    private final Map<Key, Model> models = new HashMap<>();
    private final Map<Key, Texture> textures = new HashMap<>();
    // Only has the textures that are from a mod
    private final Map<Key, ModInfo> textureOwners = new HashMap<>();

    /**
     * @param mods the mods. If multiple have the same asset, the first one is used.
     * @param modPacks the packs of each mod, by mod id. A mod has multiple if it has multiple roots.
     * @param vanillaPack the vanilla pack, which is used for anything that isn't in a mod
     */
    public ModAssets(@NotNull Collection<ModInfo> mods, @NotNull Map<String, List<ResourcePack>> modPacks, @NotNull ResourcePack vanillaPack) {
        for (ModInfo mod : mods) {
            for (ResourcePack pack : modPacks.get(mod.id())) {
                addAssets(pack);
                pack.textures().forEach(texture -> this.textureOwners.putIfAbsent(texture.key(), mod));
            }
        }

        addAssets(vanillaPack);
    }

    private void addAssets(ResourcePack pack) {
        pack.models().forEach(model -> this.models.putIfAbsent(model.key(), model));
        pack.textures().forEach(texture -> this.textures.putIfAbsent(texture.key(), texture));
    }

    @Override
    @Nullable
    public Model model(@NotNull Key key) {
        return this.models.get(key);
    }

    /**
     * Gets a texture.
     *
     * @param key the key of the texture, as used in models
     * @return the texture, or null if it doesn't exist
     */
    @Nullable
    public Texture texture(@NotNull Key key) {
        return this.textures.get(textureFile(key));
    }

    /**
     * Gets the mod that a texture is from.
     *
     * @param key the key of the texture, as used in models
     * @return the mod, or null if it is from vanilla or doesn't exist
     */
    @Nullable
    public ModInfo textureOwner(@NotNull Key key) {
        return this.textureOwners.get(textureFile(key));
    }

    private static Key textureFile(Key key) {
        return Key.key(key.namespace(), key.value() + ".png");
    }
}
