package org.geysermc.hydraulic.entity;

import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.entity.vehicle.boat.ChestBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import org.geysermc.mcprotocollib.protocol.data.game.entity.type.EntityType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.util.HashMap;
import java.util.Map;

/**
 * Finds the vanilla entity that is closest to a modded one. Players see it when the modded entity can't be converted.
 */
final class VanillaLookalikes {
    private static final Map<Class<?>, EntityType> TYPES = vanillaTypes();
    // The entities that stand in for all others of their kind
    private static final Map<Class<?>, EntityType> STAND_INS = Map.of(
            Monster.class, EntityType.ZOMBIE,
            Animal.class, EntityType.PIG,
            AbstractFish.class, EntityType.COD,
            AbstractVillager.class, EntityType.VILLAGER,
            AbstractArrow.class, EntityType.ARROW,
            AbstractHurtingProjectile.class, EntityType.SMALL_FIREBALL,
            ThrowableItemProjectile.class, EntityType.SNOWBALL,
            AbstractMinecart.class, EntityType.MINECART
    );

    private VanillaLookalikes() {
    }

    /**
     * Finds the vanilla entity that a modded one extends.
     *
     * @param entityClass the class of the modded entity
     * @return the vanilla entity, or null if it doesn't extend one
     */
    @Nullable
    static EntityType parent(@NotNull Class<?> entityClass) {
        return closest(entityClass, TYPES);
    }

    /**
     * Finds the vanilla entity that looks like a modded one that doesn't extend any.
     *
     * @param entityClass the class of the modded entity
     * @return the vanilla entity, or null if nothing looks like it
     */
    @Nullable
    static EntityType standIn(@NotNull Class<?> entityClass) {
        return closest(entityClass, STAND_INS);
    }

    @Nullable
    private static EntityType closest(Class<?> entityClass, Map<Class<?>, EntityType> types) {
        for (Class<?> type = entityClass; type != null; type = type.getSuperclass()) {
            EntityType found = types.get(type);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    // The game only keeps the class of an entity in the type of the field, such as EntityType<Zombie>
    private static Map<Class<?>, EntityType> vanillaTypes() {
        Map<Class<?>, EntityType> types = new HashMap<>();
        types.put(Boat.class, EntityType.OAK_BOAT);
        types.put(ChestBoat.class, EntityType.OAK_CHEST_BOAT);
        for (Field field : EntityTypes.class.getFields()) {
            if (field.getGenericType() instanceof ParameterizedType type && type.getActualTypeArguments()[0] instanceof Class<?> entityClass) {
                types.putIfAbsent(entityClass, EntityType.valueOf(field.getName()));
            }
        }
        return types;
    }
}
