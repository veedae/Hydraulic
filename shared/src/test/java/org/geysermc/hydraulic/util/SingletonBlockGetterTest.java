package org.geysermc.hydraulic.util;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SingletonBlockGetterTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void columnsOfABlockEnd() {
        BlockGetter level = new SingletonBlockGetter(Blocks.CHAIN_COMMAND_BLOCK.defaultBlockState());
        for (Direction direction : Direction.values()) {
            assertTrue(level.getBlockState(BlockPos.ZERO.relative(direction)).is(Blocks.CHAIN_COMMAND_BLOCK));

            int length = 0;
            while (length < 1000 && level.getBlockState(BlockPos.ZERO.relative(direction, length)).is(Blocks.CHAIN_COMMAND_BLOCK)) {
                length++;
            }
            assertTrue(length < 1000, "No end " + direction);
        }
    }
}
