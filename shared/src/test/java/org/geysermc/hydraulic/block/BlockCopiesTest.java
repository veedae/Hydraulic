package org.geysermc.hydraulic.block;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BlockCopiesTest {
    @Test
    void originalIsInThePath() {
        assertEquals(Identifier.parse("minecraft:oak_fence"), BlockCopies.original(Identifier.parse("diagonalfences:minecraft/oak_fence")));
        assertEquals(Identifier.parse("stoneworks:walls/slate"), BlockCopies.original(Identifier.parse("diagonalwalls:stoneworks/walls/slate")));
    }

    @Test
    void mostBlocksHaveNoOriginal() {
        assertNull(BlockCopies.original(Identifier.parse("create:belt")));
    }
}
