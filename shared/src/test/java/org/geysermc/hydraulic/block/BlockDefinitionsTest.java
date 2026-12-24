package org.geysermc.hydraulic.block;

import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.protocol.bedrock.data.BlockPropertyData;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockDefinitionsTest {
    @Test
    void blocksWithTheSamePermutationsFollowEachOther() {
        List<BlockPropertyData> sorted = BlockDefinitions.sort(List.of(
                block("mod:a_stairs", "facing"), block("mod:a_slab", "type"), block("mod:b_stairs", "facing"), block("mod:b_slab", "type")
        ));

        assertEquals(List.of("mod:a_stairs", "mod:b_stairs", "mod:a_slab", "mod:b_slab"), sorted.stream().map(BlockPropertyData::getName).toList());
    }

    @Test
    void sortingMakesThePacketSmaller() {
        List<BlockPropertyData> blocks = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            for (String kind : List.of("stairs", "slab", "wall", "fence", "door", "gate")) {
                blocks.add(block("mod:" + kind + i, IntStream.range(0, 1000).map(part -> part * kind.hashCode()).mapToObj(Integer::toString).toArray(String[]::new)));
            }
        }

        assertTrue(BlockDefinitions.compressedSize(BlockDefinitions.sort(blocks)) < BlockDefinitions.compressedSize(blocks) / 2);
    }

    private static BlockPropertyData block(String name, String... conditions) {
        List<NbtMap> permutations = List.of(conditions).stream().map(condition -> NbtMap.builder().putString("condition", condition).build()).toList();
        return new BlockPropertyData(name, NbtMap.builder().putList("permutations", NbtType.COMPOUND, permutations).build());
    }
}
