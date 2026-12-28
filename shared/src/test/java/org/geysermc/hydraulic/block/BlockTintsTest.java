package org.geysermc.hydraulic.block;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BlockTintsTest {
    private static final BlockTint FIRST = new BlockTint(null, 0x112233);
    private static final BlockTint OTHER = new BlockTint("grass", 0xFFFFFF);

    @Test
    void facesWithoutAnIndexAreNotTinted() {
        assertEquals(BlockTint.NONE, new BlockTints(List.of(FIRST), OTHER, false).get(-1, true));
    }

    @Test
    void indexesPickTheirLayer() {
        BlockTints tints = new BlockTints(List.of(FIRST), OTHER, false);
        assertEquals(FIRST, tints.get(0, false));
        assertEquals(OTHER, tints.get(1, false));
    }

    @Test
    void guessesOnlyTintGrayscaleTextures() {
        BlockTints tints = new BlockTints(List.of(), OTHER, true);
        assertEquals(OTHER, tints.get(0, true));
        assertEquals(BlockTint.NONE, tints.get(0, false));
    }
}
