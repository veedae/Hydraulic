package org.geysermc.hydraulic.particle;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ParticleEffectTest {
    private static final Identifier TYPE = Identifier.fromNamespaceAndPath("test", "spark");

    @Test
    void namesEveryVariantDifferently() {
        List<String> identifiers = ParticleEffect.all(TYPE).stream().map(ParticleEffect::identifier).toList();
        assertEquals(identifiers.size(), identifiers.stream().distinct().count());
        assertEquals("test:spark", identifiers.getFirst());
    }

    @Test
    void fallsBackToTheFirstPoint() {
        JsonObject effect = new ParticleEffect(TYPE, ParticleFacing.CAMERA, false).toJson("textures/particles/test/spark", 2)
                .getAsJsonObject("particle_effect");
        JsonArray nodes = effect.getAsJsonObject("curves").getAsJsonObject("variable.size").getAsJsonArray("nodes");
        String first = "variable.size_0 ?? " + ParticleChannel.SIZE.defaultValue();

        assertEquals(ParticleChannel.POINTS, nodes.size());
        assertEquals(first, nodes.get(0).getAsString());
        assertEquals("variable.size_9 ?? " + first, nodes.get(9).getAsString());
    }
}
