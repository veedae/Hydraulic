package org.geysermc.hydraulic.entity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.util.HashMap;
import java.util.Map;

/**
 * Shows the entities that couldn't be converted as the vanilla ones that are the most like them.
 */
public final class VanillaLookalikes {
    private static final Map<Class<?>, EntityType<?>> TYPES = types();

    private VanillaLookalikes() {
    }

    /**
     * Replaces the type of an entity if Bedrock doesn't have anything to show it with.
     *
     * @param packet the packet that spawns the entity
     * @param entity the entity
     * @return the packet to send to a Bedrock player instead, which is the same one if the entity can be shown
     */
    @NotNull
    public static ClientboundAddEntityPacket disguise(@NotNull ClientboundAddEntityPacket packet, @NotNull Entity entity) {
        int type = BuiltInRegistries.ENTITY_TYPE.getId(entity.getType());
        if (!CustomEntityTypes.isCustom(type) || CustomEntityTypes.byJavaId(type) != null) {
            return packet;
        }

        return new ClientboundAddEntityPacket(
                packet.getId(), packet.getUUID(), packet.getX(), packet.getY(), packet.getZ(), packet.getXRot(), packet.getYRot(),
                of(entity.getClass()), packet.getData(), packet.getMovement(), packet.getYHeadRot()
        );
    }

    /**
     * Gets the vanilla entity type that is the most like an entity.
     *
     * @param entityClass the class of the entity
     * @return the type of the closest class it extends
     */
    @NotNull
    static EntityType<?> of(@NotNull Class<?> entityClass) {
        Class<?> closest = entityClass;
        while (!TYPES.containsKey(closest)) {
            closest = closest.getSuperclass();
        }
        return TYPES.get(closest);
    }

    private static Map<Class<?>, EntityType<?>> types() {
        Map<Class<?>, EntityType<?>> types = new HashMap<>();
        for (Field field : EntityTypes.class.getFields()) {
            if (field.getGenericType() instanceof ParameterizedType type && type.getActualTypeArguments()[0] instanceof Class<?> entityClass) {
                try {
                    types.putIfAbsent(entityClass, (EntityType<?>) field.get(null));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }

        // Players need more than a type to be shown
        types.remove(Player.class);

        // No entity type is made from these themselves
        types.put(AbstractArrow.class, EntityTypes.ARROW);
        types.put(AbstractBoat.class, EntityTypes.OAK_BOAT);
        types.put(AbstractHorse.class, EntityTypes.HORSE);
        types.put(AbstractMinecart.class, EntityTypes.MINECART);
        types.put(Projectile.class, EntityTypes.SNOWBALL);
        types.put(WaterAnimal.class, EntityTypes.COD);
        types.put(Animal.class, EntityTypes.PIG);
        types.put(Monster.class, EntityTypes.ZOMBIE);
        types.put(LivingEntity.class, EntityTypes.ALLAY);
        // Can't be seen, which is better than something wrong
        types.put(Entity.class, EntityTypes.INTERACTION);
        return types;
    }
}
