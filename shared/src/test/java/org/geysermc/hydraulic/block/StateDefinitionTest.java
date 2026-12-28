package org.geysermc.hydraulic.block;

import com.google.gson.JsonParser;
import net.kyori.adventure.key.Key;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WallSide;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import team.unnamed.creative.metadata.pack.PackFormat;
import team.unnamed.creative.serialize.minecraft.blockstate.BlockStateSerializer;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StateDefinitionTest {
    private static BlockState fence;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        fence = Blocks.OAK_FENCE.defaultBlockState();
    }

    @Test
    void variantsCanLeaveOutProperties() {
        String json = "{'variants': {'lit=false': {'model': 'off'}, 'lit=true': {'model': 'on'}}}";
        assertEquals(List.of("off"), models(json, Blocks.FURNACE.defaultBlockState()));
        assertEquals(List.of("on"), models(json, Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.LIT, true)));
    }

    @Test
    void emptyVariantMatchesEverything() {
        assertEquals(List.of("block"), models("{'variants': {'': {'model': 'block'}}}", fence));
    }

    @Test
    void everyMatchingPartIsUsed() {
        String json = "{'multipart': [{'apply': {'model': 'post'}},"
                + "{'when': {'north': 'true'}, 'apply': {'model': 'north'}},"
                + "{'when': {'east': 'true'}, 'apply': {'model': 'east'}}]}";
        assertEquals(List.of("post"), models(json, fence));
        assertEquals(List.of("post", "north", "east"), models(json, fence.setValue(FenceBlock.NORTH, true).setValue(FenceBlock.EAST, true)));
    }

    @Test
    void conditionsCanHaveMultipleValues() {
        String json = "{'multipart': [{'when': {'north': 'low|tall'}, 'apply': {'model': 'side'}}]}";
        BlockState wall = Blocks.COBBLESTONE_WALL.defaultBlockState();
        assertEquals(List.of(), models(json, wall));
        assertEquals(List.of("side"), models(json, wall.setValue(WallBlock.NORTH, WallSide.LOW)));
        assertEquals(List.of("side"), models(json, wall.setValue(WallBlock.NORTH, WallSide.TALL)));
    }

    @Test
    void conditionsCanBeCombined() {
        String or = "{'multipart': [{'when': {'OR': [{'north': 'true'}, {'east': 'true', 'west': 'true'}]}, 'apply': {'model': 'part'}}]}";
        assertEquals(List.of(), models(or, fence));
        assertEquals(List.of(), models(or, fence.setValue(FenceBlock.EAST, true)));
        assertEquals(List.of("part"), models(or, fence.setValue(FenceBlock.NORTH, true)));
        assertEquals(List.of("part"), models(or, fence.setValue(FenceBlock.EAST, true).setValue(FenceBlock.WEST, true)));
    }

    // Gets the models that are drawn for a state
    private static List<String> models(String json, BlockState state) {
        return new StateDefinition(BlockStateSerializer.INSTANCE.deserializeFromJson(JsonParser.parseString(json), Key.key("block"), PackFormat.UNKNOWN))
                .variants(state).stream()
                .map(variant -> variant.variants().getFirst().model().value())
                .toList();
    }
}
