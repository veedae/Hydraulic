package org.geysermc.hydraulic.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import static org.geysermc.mcprotocollib.protocol.data.game.entity.type.EntityType.OAK_BOAT;
import static org.geysermc.mcprotocollib.protocol.data.game.entity.type.EntityType.PIG;
import static org.geysermc.mcprotocollib.protocol.data.game.entity.type.EntityType.ZOMBIE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class VanillaLookalikesTest {
    @Test
    void entitiesLookLikeTheOneTheyExtend() {
        assertEquals(ZOMBIE, VanillaLookalikes.parent(Mummy.class));
        assertEquals(OAK_BOAT, VanillaLookalikes.parent(Boat.class));
    }

    @Test
    void otherEntitiesLookLikeTheirKind() {
        assertNull(VanillaLookalikes.parent(Deer.class));
        assertEquals(PIG, VanillaLookalikes.standIn(Deer.class));
        assertEquals(ZOMBIE, VanillaLookalikes.standIn(Reaper.class));
        assertNull(VanillaLookalikes.standIn(net.minecraft.world.entity.Entity.class));
    }

    private static class Mummy extends Zombie {
        Mummy(EntityType<? extends Zombie> type, Level level) {
            super(type, level);
        }
    }

    private abstract static class Deer extends Animal {
        Deer(EntityType<? extends Animal> type, Level level) {
            super(type, level);
        }
    }

    private abstract static class Reaper extends PathfinderMob {
        Reaper(EntityType<? extends PathfinderMob> type, Level level) {
            super(type, level);
        }
    }
}
