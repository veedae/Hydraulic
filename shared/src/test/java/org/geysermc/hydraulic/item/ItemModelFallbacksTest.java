package org.geysermc.hydraulic.item;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ItemModelFallbacksTest {
    @Test
    void vanillaModelsStayTheSame() {
        String model = "{type: 'minecraft:model', model: 'mod:item/gem', tints: [{type: 'minecraft:dye', default: 1}]}";
        assertFallback(model, model);
    }

    @Test
    void moddedRendererUsesItsBase() {
        assertFallback("{type: 'minecraft:model', model: 'mod:item/raygun'}",
                "{type: 'minecraft:special', base: 'mod:item/raygun', model: {type: 'mod:renderer'}}");
    }

    @Test
    void moddedHeadUsesItsBase() {
        assertFallback("{type: 'minecraft:model', model: 'minecraft:item/template_skull'}",
                "{type: 'minecraft:special', base: 'minecraft:item/template_skull', model: {type: 'minecraft:head', kind: 'mod:golem'}}");
    }

    @Test
    void moddedTintIsLeftOut() {
        assertFallback("{type: 'minecraft:model', model: 'mod:item/bean', tints: [{type: 'minecraft:constant', value: 16777215}]}",
                "{type: 'minecraft:model', model: 'mod:item/bean', tints: [{type: 'mod:bean'}]}");
    }

    @Test
    void moddedPropertyUsesTheFallback() {
        assertFallback("{type: 'minecraft:model', model: 'mod:item/off'}",
                "{type: 'minecraft:select', property: 'mod:state', cases: [{when: 'on', model: {type: 'minecraft:model', model: 'mod:item/on'}}], fallback: {type: 'minecraft:model', model: 'mod:item/off'}}");
    }

    @Test
    void moddedPropertyWithoutFallbackUsesTheFirstCase() {
        assertFallback("{type: 'minecraft:model', model: 'mod:item/on'}",
                "{type: 'select', property: 'mod:state', cases: [{when: 'on', model: {type: 'minecraft:model', model: 'mod:item/on'}}]}");
    }

    @Test
    void unknownModelIsEmpty() {
        assertFallback("{type: 'minecraft:empty'}", "{type: 'mod:upgrade', side: 'left'}");
    }

    private static void assertFallback(String expected, String model) {
        assertEquals(parse(expected), ItemModelFallbacks.vanilla(parse(model)));
    }

    private static JsonObject parse(String json) {
        return JsonParser.parseString(json).getAsJsonObject();
    }
}
