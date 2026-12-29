package org.geysermc.hydraulic.entity;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;

class VanillaLookalikesTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void usesTheTypeMadeFromTheClass() {
        assertSame(EntityTypes.HUSK, VanillaLookalikes.of(Husk.class));
        assertSame(EntityTypes.SKELETON, VanillaLookalikes.of(Skeleton.class));
        assertSame(EntityTypes.ITEM_FRAME, VanillaLookalikes.of(ItemFrame.class));
        assertSame(EntityTypes.CHEST_MINECART, VanillaLookalikes.of(MinecartChest.class));
    }

    @Test
    void fallsBackToWhatIsExtended() {
        assertSame(EntityTypes.SKELETON, VanillaLookalikes.of(ModdedSkeleton.class));
        assertSame(EntityTypes.ZOMBIE, VanillaLookalikes.of(Monster.class));
        assertSame(EntityTypes.PIG, VanillaLookalikes.of(Animal.class));
        assertSame(EntityTypes.ALLAY, VanillaLookalikes.of(Mob.class));
        assertSame(EntityTypes.INTERACTION, VanillaLookalikes.of(Entity.class));
    }

    private abstract static class ModdedSkeleton extends Skeleton {
        private ModdedSkeleton() {
            super(null, null);
        }
    }
}
