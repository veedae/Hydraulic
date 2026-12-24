package org.geysermc.hydraulic.item;

import org.geysermc.pack.bedrock.resource.animations.actoranimation.Animations;
import org.geysermc.pack.bedrock.resource.animations.actoranimation.animations.Bones;
import org.junit.jupiter.api.Test;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.ItemTransform;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ItemViewTest {
    private static final Map<ItemTransform.Type, ItemTransform> DISPLAY = Map.of(ItemTransform.Type.THIRDPERSON_RIGHTHAND,
            ItemTransform.transform().translation(new Vector3Float(1, 2, 3)).rotation(new Vector3Float(0, 0, 90)).scale(new Vector3Float(2, 2, 2)).build());

    @Test
    void itemIsPutInTheHand() {
        Bones bone = pose("third_person_main_hand", Map.of());

        assertVector(new float[] { 0, 13, -3 }, bone.position().get("0.0").post());
        assertVector(new float[] { 90, 0, 0 }, bone.rotation().get("0.0").post());
        assertVector(new float[] { 1, 1, 1 }, bone.scale().get("0.0").post());
    }

    @Test
    void transformIsTurnedWithTheHand() {
        Bones bone = pose("third_person_main_hand", DISPLAY);

        assertVector(new float[] { -1, 16, -5 }, bone.position().get("0.0").post());
        assertVector(new float[] { 2, 2, 2 }, bone.scale().get("0.0").post());
    }

    @Test
    void leftHandMirrorsTheRightHand() {
        Bones bone = pose("third_person_off_hand", DISPLAY);

        assertVector(new float[] { 1, 16, -5 }, bone.position().get("0.0").post());
    }

    private static Bones pose(String name, Map<ItemTransform.Type, ItemTransform> display) {
        ItemView view = ItemView.ALL.stream().filter(entry -> entry.name().equals(name)).findFirst().orElseThrow();
        Animations animation = view.pose(display, "item");
        return animation.bones().get("item");
    }

    private static void assertVector(float[] expected, String[] actual) {
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], Float.parseFloat(actual[i]), 0.001f);
        }
    }
}
