package org.geysermc.hydraulic.pack;

import net.kyori.adventure.key.Key;
import org.jetbrains.annotations.NotNull;
import team.unnamed.creative.atlas.Atlas;
import team.unnamed.creative.atlas.AtlasSource;
import team.unnamed.creative.atlas.DirectoryAtlasSource;
import team.unnamed.creative.atlas.SingleAtlasSource;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Finds the textures of sprites that atlases give a different name than their file has.
 */
final class RenamedSprites {
    // The sprite -> the texture
    private final Map<Key, Key> sprites = new HashMap<>();
    // What the names of sprites start with -> the directory of their textures
    private final Map<String, String> directories = new LinkedHashMap<>();

    /**
     * Adds the sprites of an atlas, except for ones that already exist.
     *
     * @param atlas the atlas
     */
    void add(@NotNull Atlas atlas) {
        for (AtlasSource source : atlas.sources()) {
            if (source instanceof SingleAtlasSource single && single.sprite() != null && !single.sprite().equals(single.resource())) {
                this.sprites.putIfAbsent(single.sprite(), single.resource());
            } else if (source instanceof DirectoryAtlasSource directory && !directory.prefix().isEmpty() && !directory.prefix().equals(directory.source() + "/")) {
                this.directories.putIfAbsent(directory.prefix(), directory.source() + "/");
            }
        }
    }

    /**
     * Gets the texture of a sprite.
     *
     * @param sprite the sprite
     * @param exists checks if there is a texture
     * @return the texture, which has the same name as the sprite if it isn't renamed
     */
    @NotNull
    Key original(@NotNull Key sprite, @NotNull Predicate<Key> exists) {
        if (exists.test(sprite)) {
            return sprite;
        }

        Key single = this.sprites.get(Key.key(sprite.asString()));
        if (single != null) {
            return single;
        }

        return this.directories.entrySet().stream()
                .filter(directory -> sprite.value().startsWith(directory.getKey()))
                .map(directory -> Key.key(sprite.namespace(), directory.getValue() + sprite.value().substring(directory.getKey().length())))
                .filter(exists)
                .findFirst()
                .orElse(sprite);
    }
}
