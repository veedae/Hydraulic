package org.geysermc.hydraulic.entity;

import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.boat.AbstractChestBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import org.geysermc.geyser.entity.BedrockEntityDefinition;
import org.geysermc.geyser.entity.EntityTypeDefinition;
import org.geysermc.geyser.entity.GeyserEntityType;
import org.geysermc.geyser.entity.VanillaEntities;
import org.geysermc.geyser.entity.VanillaEntityType;
import org.geysermc.geyser.entity.factory.EntityFactory;
import org.geysermc.geyser.entity.type.Entity;
import org.geysermc.geyser.entity.type.ProjectileEntity;
import org.geysermc.geyser.entity.type.living.AgeableEntity;
import org.geysermc.geyser.entity.type.living.MobEntity;
import org.geysermc.hydraulic.entity.runtime.SyncedValues;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * What Geyser treats the entities that extend one of vanilla's classes as, so that they move, are ridden and can be
 * interacted with the way they are on Java.
 *
 * @param entityClass the vanilla class
 * @param type an entity type made from that class, or from one that extends it
 * @param factory creates Geyser's equivalent of the class
 */
record VanillaCounterpart<T extends Entity>(@NotNull Class<?> entityClass, @NotNull VanillaEntityType<? extends T> type, @NotNull EntityFactory<T> factory) {
    // The first that an entity extends is used, so classes come before the ones they extend themselves
    private static final List<VanillaCounterpart<?>> COUNTERPARTS = List.of(
        of(AbstractChestBoat.class, VanillaEntities.OAK_CHEST_BOAT),
        of(AbstractBoat.class, VanillaEntities.OAK_BOAT),
        of(AbstractMinecart.class, VanillaEntities.MINECART),
        of(AbstractArrow.class, VanillaEntities.SPECTRAL_ARROW),
        of(ThrowableItemProjectile.class, VanillaEntities.SNOWBALL),
        new VanillaCounterpart<>(ThrowableProjectile.class, VanillaEntities.SNOWBALL, ProjectileEntity::new),
        of(AbstractHurtingProjectile.class, VanillaEntities.DRAGON_FIREBALL),
        of(AbstractHorse.class, VanillaEntities.SKELETON_HORSE),
        new VanillaCounterpart<>(AgeableMob.class, VanillaEntities.POLAR_BEAR, AgeableEntity::new),
        new VanillaCounterpart<>(Mob.class, VanillaEntities.GIANT, MobEntity::new),
        new VanillaCounterpart<>(LivingEntity.class, VanillaEntities.GIANT, org.geysermc.geyser.entity.type.LivingEntity::new)
    );
    private static final VanillaCounterpart<?> OTHER = new VanillaCounterpart<>(net.minecraft.world.entity.Entity.class, VanillaEntities.EVOKER_FANGS, Entity::new);

    private static <T extends Entity> VanillaCounterpart<T> of(@NotNull Class<?> entityClass, @NotNull VanillaEntityType<T> type) {
        return new VanillaCounterpart<>(entityClass, type, type.factory());
    }

    /**
     * Gets the counterpart of a modded entity.
     *
     * @param entityClass the class of the entity
     * @return the counterpart
     */
    @NotNull
    static VanillaCounterpart<?> of(@NotNull Class<?> entityClass) {
        for (VanillaCounterpart<?> counterpart : COUNTERPARTS) {
            if (counterpart.entityClass().isAssignableFrom(entityClass)) {
                return counterpart;
            }
        }

        return OTHER;
    }

    /**
     * Defines a modded entity type for Geyser.
     *
     * @param type the entity type
     * @param width how wide its entities are
     * @param height how tall its entities are
     * @param bedrock what Bedrock is told its entities are
     * @return the definition
     */
    @NotNull
    @SuppressWarnings({"unchecked", "rawtypes"})
    EntityTypeDefinition<T> define(@NotNull GeyserEntityType type, float width, float height, @NotNull BedrockEntityDefinition bedrock) {
        // The entity type can be made from a class that extends this one, and syncs more than modded entities do
        List translators = this.type.translators().subList(0, SyncedValues.count(this.entityClass));
        return new VanillaEntityType<>(this.factory, type, width, height, 0, bedrock, translators);
    }
}
