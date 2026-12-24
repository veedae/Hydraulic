package org.geysermc.hydraulic.util;

import net.kyori.adventure.key.Key;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HydraulicKeyTest {
    @Test
    void findsOtherKeysInMaps() {
        HydraulicKey key = HydraulicKey.of(Key.key("mod", "gem"));

        assertEquals("gem", Map.of(Key.key("mod", "gem"), "gem").get(key));
        assertEquals("gem", Map.of(Identifier.fromNamespaceAndPath("mod", "gem"), "gem").get(key));
    }
}
