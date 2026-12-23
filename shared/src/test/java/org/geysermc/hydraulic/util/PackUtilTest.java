package org.geysermc.hydraulic.util;

import net.kyori.adventure.key.Key;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PackUtilTest {
    @Test
    void findsTexturesInTheBlockFolder() {
        assertEquals("mod:stone/smooth", PackUtil.blockTextureId(Key.key("mod", "block/stone/smooth.png")));
        assertEquals("textures/blocks/mod/stone/smooth", PackUtil.blockTextureLocation("mod", Key.key("mod", "block/stone/smooth.png")));
    }

    @Test
    void findsTexturesInOtherFolders() {
        assertEquals("mod:entity/chest", PackUtil.blockTextureId(Key.key("mod", "entity/chest.png")));
        assertEquals("textures/entity/mod/chest", PackUtil.blockTextureLocation("mod", Key.key("mod", "entity/chest.png")));
        assertEquals("textures/items/mod/lamp", PackUtil.blockTextureLocation("mod", Key.key("mod", "item/lamp.png")));
    }
}
