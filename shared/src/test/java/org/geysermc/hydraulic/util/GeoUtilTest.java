package org.geysermc.hydraulic.util;

import net.kyori.adventure.key.Key;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GeoUtilTest {
    @Test
    void keepsTheFoldersOfAModelInItsGeometryName() {
        assertEquals("geometry.mod.window_parent_base", GeoUtil.blockGeometry(Key.key("mod", "block/window/parent/base")));
        assertEquals("geometry.mod.window", GeoUtil.blockGeometry(Key.key("mod", "block/window")));
    }

    @Test
    void leavesOutTheVanillaNamespace() {
        assertEquals("geometry.stone", GeoUtil.blockGeometry(Key.key("block/stone")));
    }
}
