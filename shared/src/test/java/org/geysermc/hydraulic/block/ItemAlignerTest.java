package org.geysermc.hydraulic.block;

import net.kyori.adventure.key.Key;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.blockstate.Variant;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.Model;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ItemAlignerTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void findsPartsOfAnItemThatIsHigherUp() {
        Model block = model(element(0, 2, 0, 2, 14, 16), element(0, 14, 0, 16, 16, 16));
        Model item = model(element(0, 6, 0, 2, 18, 16), element(0, 18, 0, 16, 20, 16), element(6, 0, 6, 10, 18, 10));
        assertBounds(new Vector3Float(6, -4, 6), new Vector3Float(10, 14, 10), ItemAligner.missingElements(block, item, block.elements()));
    }

    @Test
    void findsPartsOfAnItemThatIsOnItsSide() {
        Model block = model(element(2, 0, 2, 14, 3, 14), element(2, 13, 2, 14, 16, 14));
        Model item = model(element(0, 2, 2, 3, 14, 14), element(13, 2, 2, 16, 14, 14), element(3, 4, 4, 13, 12, 12));
        assertBounds(new Vector3Float(4, 3, 4), new Vector3Float(12, 13, 12), ItemAligner.missingElements(block, item, block.elements()));
    }

    @Test
    void leavesOutTheOtherHalfOfTheBlock() {
        Model bottom = model(element(0, 0, 0, 16, 16, 16));
        Model top = model(element(2, 0, 2, 14, 8, 14));
        Model item = model(element(0, 0, 0, 16, 16, 16), element(2, 16, 2, 14, 24, 14));
        List<Element> known = Stream.concat(bottom.elements().stream(), top.elements().stream()).toList();
        assertEquals(List.of(), ItemAligner.missingElements(bottom, item, known));
        assertEquals(List.of(), ItemAligner.missingElements(top, item, known));
    }

    @Test
    void leavesOutItemsThatLookDifferent() {
        Model block = model(element(0, 0, 0, 16, 16, 16));
        Model item = model(element(0, 0, 0, 16, 8, 16), element(4, 8, 4, 12, 16, 12));
        assertEquals(List.of(), ItemAligner.missingElements(block, item, block.elements()));
    }

    @Test
    void turnsAnItemToTheOutlineOfTheBlock() {
        BlockState ladder = Blocks.LADDER.defaultBlockState();
        // The same turns as vanilla's buttons, which are also made lying on the ground
        Model item = model(element(0, 0, 0, 16, 3, 16));
        assertTurn(90, 0, item, ladder.setValue(LadderBlock.FACING, Direction.NORTH));
        assertTurn(90, 270, item, ladder.setValue(LadderBlock.FACING, Direction.WEST));
    }

    @Test
    void turnsAnItemTheUsualWayWithoutAnOutline() {
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        Model item = model(element(-8, 4, -8, 24, 12, 24));
        assertTurn(0, 0, item, log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
        assertTurn(90, 90, item, log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
    }

    private static void assertTurn(int x, int y, Model item, BlockState state) {
        Variant variant = ItemAligner.turn(item, state, state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
        assertEquals(Variant.builder().model(item.key()).x(x).y(y).build(), variant);
    }

    private static void assertBounds(Vector3Float from, Vector3Float to, List<Element> elements) {
        assertEquals(1, elements.size());
        assertEquals(from, elements.getFirst().from());
        assertEquals(to, elements.getFirst().to());
    }

    private static Element element(float fromX, float fromY, float fromZ, float toX, float toY, float toZ) {
        return Element.element().from(fromX, fromY, fromZ).to(toX, toY, toZ)
                .faces(Map.of(CubeFace.UP, ElementFace.face().texture("#0").build()))
                .build();
    }

    private static Model model(Element... elements) {
        return Model.model().key(Key.key("mod:block/machine")).elements(List.of(elements)).build();
    }
}
