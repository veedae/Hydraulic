package org.geysermc.hydraulic.entity;

import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RendererSummaryTest {
    private static final Value IS_BABY = new Value.InstanceField(new Value.Parameter(0), "example/State", "isBaby");
    private static final Value ADULT = Value.literal("adult");
    private static final Value BABY = Value.literal("baby");

    @Test
    void picksModelsByAge() {
        RendererSummary renderer = drawing(new Value.Conditional(IS_BABY, BABY, ADULT));
        assertEquals(List.of(ADULT), renderer.modelSources(false));
        assertEquals(List.of(BABY), renderer.modelSources(true));
    }

    @Test
    void understandsComparisonsWithZero() {
        Value notBaby = new Value.Operation(Value.Operator.EQUAL, List.of(IS_BABY, Value.literal(0)));
        assertEquals(List.of(ADULT), drawing(new Value.Conditional(notBaby, ADULT, BABY)).modelSources(false));
        assertEquals(List.of(BABY), drawing(new Value.Conditional(notBaby, ADULT, BABY)).modelSources(true));
    }

    @Test
    void understandsNegatedConditions() {
        Value notBaby = new Value.Operation(Value.Operator.LOGICAL_NOT, List.of(IS_BABY));
        assertEquals(List.of(BABY), drawing(new Value.Conditional(notBaby, ADULT, BABY)).modelSources(true));
    }

    @Test
    void keepsOtherConditions() {
        Value either = new Value.Conditional(new Value.Unknown("something else"), BABY, ADULT);
        assertEquals(List.of(either), drawing(either).modelSources(false));
    }

    @Test
    void findsTheItemTheEntityIsAskedFor() {
        Value stack = new Value.InstanceCall("example/Entity", "carried", new Value.Parameter(0), List.of());
        Value update = new Value.InstanceCall("net/minecraft/client/renderer/item/ItemModelResolver", "updateForNonLiving", new Value.This(), List.of(new Value.Parameter(1), stack));
        Summary extract = new Summary(null, List.of(), List.of(new Summary.Invocation(null, update)));
        assertEquals(stack, new RendererSummary("example/Renderer", null, extract, null, null, null, null, false, null).shownItem());
        assertNull(drawing(ADULT).shownItem());
    }

    private static RendererSummary drawing(Value model) {
        return new RendererSummary("example/Renderer", null, null, null, model, null, null, true, null);
    }
}
