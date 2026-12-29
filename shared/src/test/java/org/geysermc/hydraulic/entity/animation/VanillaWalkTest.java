package org.geysermc.hydraulic.entity.animation;

import org.geysermc.conduit.Summary;
import org.geysermc.hydraulic.entity.JavaEntityModel;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class VanillaWalkTest {
    @Test
    void movesLegsAndTheHead() {
        JavaEntityModel model = new JavaEntityModel("example", "horse", "main", 64, 64, List.of(
            part("body", part("neck2", part("head2"), part("headpiece_head"))),
            part("front_left_leg", part("lower_leg")), part("front_right_leg"), part("back_left_leg"), part("back_right_leg")), 1);

        BoneMap bones = BoneMap.of(new Summary(null, List.of(), List.of()), model);
        AnimationCompiler.CompiledAnimation animation = AnimationCompiler.compile("animation.horse", "hyd", VanillaWalk.setupAnim(model), bones, 1, Map.of(),
            field -> RenderStateQueries.query(field, true), LoggerFactory.getLogger("test"));
        assertNotNull(animation);

        Map<String, String> pitch = animation.channels().stream().collect(Collectors.toMap(AnimationCompiler.Channel::bone, channel -> channel.molang()[0]));
        assertEquals(List.of("back_left_leg", "back_right_leg", "front_left_leg", "front_right_leg", "head2"), pitch.keySet().stream().sorted().toList());
        assertEquals(pitch.get("front_left_leg"), pitch.get("back_right_leg"));
        assertNotEquals(pitch.get("front_left_leg"), pitch.get("front_right_leg"));
    }

    private static JavaEntityModel.Part part(String name, JavaEntityModel.Part... children) {
        return new JavaEntityModel.Part(name, JavaEntityModel.Pose.ZERO, List.of(), List.of(children));
    }
}
