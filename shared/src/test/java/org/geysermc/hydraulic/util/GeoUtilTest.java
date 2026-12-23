package org.geysermc.hydraulic.util;

import net.kyori.adventure.key.Key;
import org.junit.jupiter.api.Test;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.Model;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GeoUtilTest {
    @Test
    void keepsTheFoldersOfAModelInItsGeometryName() {
        assertEquals("geometry.mod.window_parent_base", GeoUtil.blockGeometry(Key.key("mod", "block/window/parent/base")));
        assertEquals("geometry.mod.window", GeoUtil.blockGeometry(Key.key("mod", "block/window")));
    }

    @Test
    void keepsVanillaModelsApartFromBedrockGeometry() {
        assertEquals("geometry.java.stairs", GeoUtil.blockGeometry(Key.key("block/stairs")));
    }

    @Test
    void sharesTheGeometryOfTheModelWithTheElements() {
        Element element = Element.element().from(0, 0, 0).to(16, 8, 16).addFace(CubeFace.UP, ElementFace.face().texture("#all").build()).build();
        Model slab = Model.model().key(Key.key("block/slab")).elements(element).build();
        Model oak = Model.model().key(Key.key("mod", "block/oak_slab")).parent(slab.key()).build();
        Model painted = Model.model().key(Key.key("mod", "block/painted_oak_slab")).parent(oak.key()).build();
        Map<Key, Model> models = Map.of(slab.key(), slab, oak.key(), oak);

        assertEquals(slab, GeoUtil.elementsSource(painted, models::get));
        assertEquals(slab, GeoUtil.elementsSource(slab, models::get));
    }

    @Test
    void stopsAtAMissingParent() {
        Model orphan = Model.model().key(Key.key("mod", "block/orphan")).parent(Key.key("mod", "block/missing")).build();

        assertEquals(orphan, GeoUtil.elementsSource(orphan, key -> null));
    }
}
