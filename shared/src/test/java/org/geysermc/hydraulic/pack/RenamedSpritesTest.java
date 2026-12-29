package org.geysermc.hydraulic.pack;

import net.kyori.adventure.key.Key;
import org.junit.jupiter.api.Test;
import team.unnamed.creative.atlas.Atlas;
import team.unnamed.creative.atlas.AtlasSource;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RenamedSpritesTest {
    private static final Set<Key> TEXTURES = Set.of(Key.key("mod:entity/stone_chest/stone"), Key.key("mod:entity/chest/wood"), Key.key("mod:entity/opened"));

    private final RenamedSprites sprites = new RenamedSprites();

    RenamedSpritesTest() {
        this.sprites.add(Atlas.atlas(Atlas.CHESTS, List.of(
                AtlasSource.directory("entity/stone_chest", "entity/chest/"),
                AtlasSource.single(Key.key("mod:entity/opened"), Key.key("mod:block/trophy"))
        )));
    }

    @Test
    void findsTexturesInRenamedDirectories() {
        assertEquals(Key.key("mod:entity/stone_chest/stone"), this.original("mod:entity/chest/stone"));
    }

    @Test
    void findsRenamedTextures() {
        assertEquals(Key.key("mod:entity/opened"), this.original("mod:block/trophy"));
    }

    @Test
    void keepsNamesOfOtherTextures() {
        assertEquals(Key.key("mod:entity/chest/wood"), this.original("mod:entity/chest/wood"));
        assertEquals(Key.key("mod:entity/chest/missing"), this.original("mod:entity/chest/missing"));
    }

    private Key original(String sprite) {
        return this.sprites.original(Key.key(sprite), TEXTURES::contains);
    }
}
