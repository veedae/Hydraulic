package org.geysermc.hydraulic.compat;

import com.google.gson.JsonParser;
import net.kyori.adventure.key.Key;
import org.geysermc.hydraulic.block.StateDefinition;
import org.geysermc.hydraulic.pack.ModAssets;
import org.junit.jupiter.api.Test;
import team.unnamed.creative.ResourcePack;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.blockstate.BlockState;
import team.unnamed.creative.metadata.pack.PackFormat;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.serialize.minecraft.blockstate.BlockStateSerializer;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DiagonalBlocksTest {
    private static final List<String> SIDES = List.of("north", "north_east", "east", "south_east", "south", "south_west", "west", "north_west");
    private static final String FENCE = "{'multipart': [{'apply': {'model': 'post'}},"
            + "{'when': {'north': 'true'}, 'apply': {'model': 'side', 'uvlock': true}},"
            + "{'when': {'east': 'true'}, 'apply': {'model': 'side', 'uvlock': true, 'y': 90}}]}";

    private final ResourcePack generated = ResourcePack.resourcePack();

    @Test
    void diagonalSidesUseTurnedModels() {
        assertEquals(List.of("post"), models("diagonalfences", FENCE));
        assertEquals(List.of("post", "side"), models("diagonalfences", FENCE, "north"));
        assertEquals(List.of("post", "side_x0_y0_z0_uvlock_diagonal_z"), models("diagonalfences", FENCE, "north_east"));
        assertEquals(List.of("post", "side", "side_x0_y90_z0_uvlock_diagonal_x"), models("diagonalfences", FENCE, "north", "south_east"));

        // The side is stretched to the corner
        Element side = this.generated.model(Key.key("side_x0_y0_z0_uvlock_diagonal_z")).elements().getFirst();
        assertEquals(new Vector3Float(0, -45, 0), side.rotation().rotation());
        assertEquals(8 - 8 * Math.sqrt(2), side.from().z(), 0.001);
    }

    @Test
    void sidesWithoutConnectionAreOnlyTurnedOnAStraightLine() {
        String pane = "{'multipart': [{'when': {'north': 'false'}, 'apply': {'model': 'noside'}}]}";
        assertEquals(List.of("noside"), models("diagonalwindows", pane));
        assertEquals(List.of("noside"), models("diagonalwindows", pane, "north_west"));
        assertEquals(List.of("noside_x0_y0_z0_diagonal_x"), models("diagonalwindows", pane, "north_west", "south_east"));
        assertEquals(List.of(), models("diagonalwindows", pane, "north_east", "south_west"));
    }

    @Test
    void centerOfWindowsTurnsAlong() {
        assertEquals(List.of("post", "side_x0_y0_z0_uvlock_diagonal_z"), models("diagonalwindows", FENCE, "north_east"));
        assertEquals(List.of("post_x0_y0_z0_diagonal_z", "side_x0_y0_z0_uvlock_diagonal_z"), models("diagonalwindows", FENCE, "north_east", "south_west"));
    }

    @Test
    void wallsOnlyHaveLowSides() {
        String wall = "{'multipart': [{'when': {'north': 'low'}, 'apply': {'model': 'side'}},"
                + "{'when': {'north': 'tall'}, 'apply': {'model': 'side_tall'}}]}";
        assertEquals(List.of(), models("diagonalwalls", wall));
        assertEquals(List.of("side"), models("diagonalwalls", wall, "north"));
        assertEquals(List.of("side_x0_y0_z0_diagonal_z"), models("diagonalwalls", wall, "north_east"));
    }

    // Gets the models that are drawn if only the given sides are connected
    private List<String> models(String mod, String original, String... connected) {
        ResourcePack pack = ResourcePack.resourcePack();
        for (String name : List.of("post", "side", "side_tall", "noside")) {
            Element element = Element.element()
                    .from(new Vector3Float(7, 0, 0))
                    .to(new Vector3Float(9, 16, 9))
                    .faces(Map.of(CubeFace.UP, ElementFace.face().texture("#texture").build()))
                    .build();
            pack.model(Model.model().key(Key.key(name)).elements(element).build());
        }

        BlockState blockState = BlockStateSerializer.INSTANCE.deserializeFromJson(JsonParser.parseString(original), Key.key("block"), PackFormat.UNKNOWN);
        BlockState diagonal = DiagonalBlocks.blockState(mod, Key.key("diagonal"), blockState, new ModAssets(List.of(), Map.of(), pack), this.generated);
        Map<String, String> properties = SIDES.stream().collect(Collectors.toMap(side -> side, side -> String.valueOf(List.of(connected).contains(side))));
        return new StateDefinition(diagonal).variants(properties).stream()
                .map(variant -> variant.variants().getFirst().model().value())
                .toList();
    }
}
