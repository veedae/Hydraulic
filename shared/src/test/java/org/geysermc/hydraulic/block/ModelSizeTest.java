package org.geysermc.hydraulic.block;

import net.kyori.adventure.key.Key;
import org.junit.jupiter.api.Test;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.ElementRotation;
import team.unnamed.creative.model.Model;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class ModelSizeTest {
    private static final Vector3Float CENTER = new Vector3Float(8, 8, 8);

    @Test
    void keepsModelsThatFit() {
        Model model = model(element(new Vector3Float(-6, 0, 0), new Vector3Float(22, 16, 16), null));
        assertSame(model, ModelSize.fit(model));
    }

    @Test
    void squeezesOnlyTheAxisThatIsTooBig() {
        Element element = ModelSize.fit(model(element(new Vector3Float(-16, 0, 0), new Vector3Float(32, 4, 16), null))).elements().getFirst();
        assertClose(new Vector3Float(8 - 14.95f, 0, 0), element.from());
        assertClose(new Vector3Float(8 + 14.95f, 4, 16), element.to());
    }

    @Test
    void countsWhereATiltedElementReaches() {
        ElementRotation tilt = new ElementRotation(CENTER, new Vector3Float(0, 90, 0), false);
        Element element = ModelSize.fit(model(element(new Vector3Float(-16, 0, 0), new Vector3Float(32, 4, 16), tilt))).elements().getFirst();
        assertClose(new Vector3Float(8 - 14.95f, 0, 0), element.from());
        assertEquals(new Vector3Float(0, 90, 0), element.rotation().rotation());
    }

    @Test
    void squeezesInsideOutElements() {
        Element element = ModelSize.fit(model(element(new Vector3Float(32, 4, 16), new Vector3Float(-16, 0, 0), null))).elements().getFirst();
        assertClose(new Vector3Float(8 + 14.95f, 4, 16), element.from());
        assertClose(new Vector3Float(8 - 14.95f, 0, 0), element.to());
    }

    private static Element element(Vector3Float from, Vector3Float to, ElementRotation rotation) {
        return Element.element().from(from).to(to).rotation(rotation).faces(Map.of(CubeFace.UP, ElementFace.face().texture("#0").build())).build();
    }

    private static Model model(Element element) {
        return Model.model().key(Key.key("mod:block/wheel")).elements(List.of(element)).build();
    }

    private static void assertClose(Vector3Float expected, Vector3Float actual) {
        assertEquals(expected.x(), actual.x(), 0.001f);
        assertEquals(expected.y(), actual.y(), 0.001f);
        assertEquals(expected.z(), actual.z(), 0.001f);
    }
}
