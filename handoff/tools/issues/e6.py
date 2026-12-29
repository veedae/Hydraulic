p='shared/src/main/java/org/geysermc/hydraulic/util/SingletonBlockGetter.java'
s=open(p).read()
s=s.replace('''public class SingletonBlockGetter implements BlockGetter {
''','''/**
 * A level where every block around the origin is the same one. Further away there is only air, as
 * blocks that look for the end of a column of themselves would never find it.
 */
public class SingletonBlockGetter implements BlockGetter {
    private static final int SIZE = 16;

''').replace('''        return this.state;
''','''        return blockPos.distManhattan(BlockPos.ZERO) <= SIZE ? this.state : Blocks.AIR.defaultBlockState();
''').replace('import net.minecraft.world.level.block.entity.BlockEntity;','import net.minecraft.world.level.block.Blocks;\nimport net.minecraft.world.level.block.entity.BlockEntity;')
open(p,'w').write(s)
p='shared/src/main/java/org/geysermc/hydraulic/block/BlockShapes.java'
s=open(p).read()
s=s.replace('''        } catch (Exception e) {
            return Shapes.block(); // Needs to be in an actual level, e.g. for a block entity''','''        } catch (Exception | LinkageError | StackOverflowError e) {
            return Shapes.block(); // Needs to be in an actual level, e.g. for a block entity, or on a client''')
open(p,'w').write(s)
p='shared/src/test/java/org/geysermc/hydraulic/block/BlockShapesTest.java'
open(p,'w').write('''package org.geysermc.hydraulic.block;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BlockShapesTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }
}
''')
