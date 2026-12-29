package org.geysermc.hydraulic.compat;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class TravelersBackpackModelsTest {
    @Test
    void usesTheBaseModel() {
        JsonElement backpack = JsonParser.parseString("""
                {"loader": "travelersbackpack:backpack", "backpackTexture": "travelersbackpack:block/backpack/bat", "particle": "minecraft:block/brown_wool"}
                """);
        assertEquals(JsonParser.parseString("""
                {"parent": "travelersbackpack:block/backpack_base", "textures": {"0": "travelersbackpack:block/backpack/bat", "particle": "minecraft:block/brown_wool"}}
                """), TravelersBackpackModels.adapt(backpack));
    }

    @Test
    void keepsOtherModels() {
        for (String json : new String[] {"{}", "[]", "{\"parent\": \"block/cube\"}", "{\"loader\": \"neoforge:obj\"}", "{\"loader\": \"travelersbackpack:backpack\"}"}) {
            JsonElement model = JsonParser.parseString(json);
            assertSame(model, TravelersBackpackModels.adapt(model));
        }
    }
}
