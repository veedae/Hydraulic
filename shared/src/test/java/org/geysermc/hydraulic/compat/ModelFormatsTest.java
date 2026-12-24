package org.geysermc.hydraulic.compat;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModelFormatsTest {
    @Test
    void fillsInTheFieldsOfTheOriginal() {
        assertRewrites(
                "{'parent': 'mod:block/base', 'textures': {'0': '$texture'}}",
                "{'fabric:type': 'mod:custom', 'texture': 'mod:block/red'}",
                "{'parent': 'mod:block/base', 'textures': {'0': 'mod:block/red'}}"
        );
    }

    @Test
    void rewritesTheVariantsOfABlockState() {
        assertRewrites(
                "{'model': '$closed', 'x': '$state.x', 'y': '$state.y'}",
                "{'variants': {'open=false': [{'loader': 'mod:custom', 'closed': 'mod:block/box', 'state': {'x': 90}}]}}",
                "{'variants': {'open=false': [{'model': 'mod:block/box', 'x': 90}]}}"
        );
    }

    @Test
    void readsTheNamesNeoForgeUses() {
        String expected = "{'parent': 'block/stone'}";
        assertRewrites(expected, "{'loader': 'mod:custom'}", expected);
        assertRewrites(expected, "{'type': 'mod:custom'}", expected);
    }

    @Test
    void keepsOtherFormats() {
        String model = "{'fabric:type': 'mod:other', 'parent': 'block/cube_all'}";
        assertRewrites("{'parent': 'block/stone'}", model, model);
    }

    private static void assertRewrites(String template, String original, String expected) {
        ModelFormats formats = new ModelFormats();
        formats.add(Map.of(Identifier.parse("mod:custom"), json(template)));
        assertEquals(json(expected), formats.rewrite(json(original)));
    }

    private static JsonElement json(String json) {
        return JsonParser.parseString(json.replace('\'', '"'));
    }
}
