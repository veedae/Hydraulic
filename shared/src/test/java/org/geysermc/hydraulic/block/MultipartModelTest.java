package org.geysermc.hydraulic.block;

import net.kyori.adventure.key.Key;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.geysermc.hydraulic.pack.PackLogListener;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.blockstate.Condition;
import team.unnamed.creative.blockstate.MultiVariant;
import team.unnamed.creative.blockstate.Selector;
import team.unnamed.creative.blockstate.Variant;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.model.ModelTexture;
import team.unnamed.creative.model.ModelTextures;
import team.unnamed.creative.texture.TextureUV;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultipartModelTest {
    private static final TextureUV FULL = TextureUV.uv(0, 0, 1, 1);

    private static final Map<Key, Model> MODELS = Map.of(
            Key.key("mod:block/core"), model("core", new Vector3Float(6, 6, 6), new Vector3Float(10, 10, 10)),
            Key.key("mod:block/arm"), model("arm", new Vector3Float(6, 6, 0), new Vector3Float(10, 10, 6))
    );

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void combinesEveryPart() {
        MultipartModel cable = cable();
        assertEquals("mod:block/cable_multipart", cable.model().key().asString());
        assertEquals(3, cable.model().elements().size());
    }

    @Test
    void partsKeepTheirOwnTextures() {
        List<Element> elements = cable().model().elements();
        String core = elements.get(0).faces().get(CubeFace.UP).texture();
        String arm = elements.get(1).faces().get(CubeFace.UP).texture();
        assertNotEquals(core, arm);
        assertEquals("mod:block/arm", cable().model().textures().variables().get(arm.substring(1)).key().asString());
    }

    @Test
    void partsAreRotatedWithTheirTextures() {
        Element east = cable().model().elements().get(2);
        assertEquals(new Vector3Float(10, 6, 6), east.from());
        assertEquals(new Vector3Float(16, 10, 10), east.to());
        assertEquals(CubeFace.EAST, east.faces().get(CubeFace.EAST).cullFace());

        // Seen from above a texture turns clockwise with the block, seen from below the other way
        assertEquals(90, east.faces().get(CubeFace.UP).rotation());
        assertEquals(270, east.faces().get(CubeFace.DOWN).rotation());
        assertEquals(0, east.faces().get(CubeFace.EAST).rotation());
    }

    @Test
    void statesOnlyShowTheirParts() {
        BlockState state = Blocks.OAK_FENCE.defaultBlockState().setValue(FenceBlock.EAST, true);
        assertEquals(List.of(true, false, true), cable().visibleElements(state));

        VisibleProperties visible = VisibleProperties.of(Blocks.OAK_FENCE, cable()::visibleElements);
        assertEquals(Map.of(
                "bone_0", "1",
                "bone_1", "query.block_property('north') == true",
                "bone_2", "query.block_property('east') == true"
        ), cable().boneVisibility(visible));
    }

    @Test
    void conditionsCanBeNested() {
        BlockState state = Blocks.OAK_FENCE.defaultBlockState().setValue(FenceBlock.NORTH, true);
        Condition east = Condition.match("east", "true");
        Condition north = Condition.match("north", "true|other");
        assertTrue(StateMatcher.matches(state, Condition.or(east, Condition.and(north, Condition.match("south", "false")))));
        assertFalse(StateMatcher.matches(state, Condition.and(north, Condition.or(east, Condition.match("south", "!false")))));
    }

    private static MultipartModel cable() {
        return MultipartModel.of(team.unnamed.creative.blockstate.BlockState.of(Key.key("mod:cable"), List.of(
                Selector.of(part("core", 0)),
                Selector.of(Condition.match("north", "true"), part("arm", 0)),
                Selector.of(Condition.match("east", "true"), part("arm", 90))
        )), MODELS::get, new PackLogListener(LoggerFactory.getLogger(MultipartModelTest.class)));
    }

    private static MultiVariant part(String model, int y) {
        return MultiVariant.of(Variant.builder().model(Key.key("mod:block/" + model)).y(y).build());
    }

    private static Model model(String name, Vector3Float from, Vector3Float to) {
        ElementFace face = ElementFace.face(FULL, "#all", null, 0, ElementFace.DEFAULT_TINT_INDEX);
        ElementFace outwards = ElementFace.face(FULL, "#all", CubeFace.NORTH, 0, ElementFace.DEFAULT_TINT_INDEX);
        return Model.model()
                .key(Key.key("mod:block/" + name))
                .textures(ModelTextures.of(List.of(), null, Map.of("all", ModelTexture.ofKey(Key.key("mod:block/" + name)))))
                .addElement(Element.element().from(from).to(to)
                        .faces(Map.of(CubeFace.NORTH, outwards, CubeFace.UP, face, CubeFace.DOWN, face)).build())
                .build();
    }
}
