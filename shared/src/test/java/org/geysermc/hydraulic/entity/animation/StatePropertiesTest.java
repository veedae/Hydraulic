package org.geysermc.hydraulic.entity.animation;

import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class StatePropertiesTest {
    private static final String RENDER_STATE = "example/CritterRenderState";
    private static final String CRITTER = "example/Critter";
    private static final Value FIRST = new Value.Parameter(0);

    @Test
    void readsFieldsOfAnEntityKeptInTheRenderState() {
        Summary extract = new Summary(null, List.of(new Summary.Assignment(new Value.Parameter(1), RENDER_STATE, "entity", FIRST)), List.of());
        StateProperties properties = new StateProperties("example", extract, 0);

        Value entity = new Value.InstanceField(FIRST, RENDER_STATE, "entity");
        assertEquals(new Value.InstanceField(FIRST, CRITTER, "mood"), properties.fromEntity(new Value.InstanceField(entity, CRITTER, "mood")));
        assertNull(properties.fromEntity(new Value.InstanceField(FIRST, RENDER_STATE, "mood")));
    }
}
