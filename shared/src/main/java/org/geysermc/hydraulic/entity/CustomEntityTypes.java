package org.geysermc.hydraulic.entity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Mob;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag;
import org.geysermc.geyser.api.util.Identifier;
import org.geysermc.geyser.entity.BedrockEntityDefinition;
import org.geysermc.geyser.entity.EntityTypeDefinition;
import org.geysermc.geyser.entity.GeyserEntityType;
import org.geysermc.geyser.entity.VanillaEntities;
import org.geysermc.geyser.entity.VanillaEntityType;
import org.geysermc.geyser.entity.factory.EntityFactory;
import org.geysermc.geyser.entity.spawn.EntitySpawnContext;
import org.geysermc.geyser.entity.type.Entity;
import org.geysermc.geyser.entity.type.living.MobEntity;
import org.geysermc.geyser.registry.Registries;
import org.geysermc.mcprotocollib.protocol.data.game.entity.type.EntityType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// TODO: Temporary class for holding custom entity types until we have a proper registry system in place. This is a stopgap
//       solution to allow for custom entities to be registered and used in the game.
public final class CustomEntityTypes {
    public static final int VANILLA_TYPE_COUNT = EntityType.values().length;

    public static final EntityType PLACEHOLDER = EntityType.ALLAY;

    private static final Map<net.minecraft.resources.Identifier, GeyserEntityType> TYPES = new ConcurrentHashMap<>();
    // Geyser looks definitions up by the MCPL type, which every custom type shares, so ours are kept here
    private static final Map<GeyserEntityType, EntityTypeDefinition<?>> DEFINITIONS = new ConcurrentHashMap<>();
    private static final Map<Spawn, Integer> SPAWNS = new ConcurrentHashMap<>();
    private static final Map<net.minecraft.resources.Identifier, Class<?>> CLASSES = new ConcurrentHashMap<>();

    public static boolean isCustom(int javaTypeId) {
        return javaTypeId >= VANILLA_TYPE_COUNT;
    }

    @NotNull
    public static GeyserEntityType byJavaId(int javaTypeId) {
        net.minecraft.world.entity.EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.byId(javaTypeId);
        net.minecraft.resources.Identifier key = BuiltInRegistries.ENTITY_TYPE.getKey(type);

        return TYPES.computeIfAbsent(key, id -> define(id, type));
    }

    /**
     * Gets the vanilla type that Geyser handles an entity as.
     *
     * @param javaTypeId the network id of the custom entity type
     * @return the vanilla entity it extends if it can't be converted, or the placeholder
     */
    @NotNull
    public static EntityType vanillaType(int javaTypeId) {
        return byJavaId(javaTypeId).mcpl();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static GeyserEntityType define(net.minecraft.resources.Identifier key, net.minecraft.world.entity.EntityType<?> type) {
        Identifier identifier = Identifier.of(key.toString());
        Class<?> entityClass = CLASSES.getOrDefault(key, net.minecraft.world.entity.Entity.class);
        BedrockEntityDefinition bedrock = Registries.BEDROCK_ENTITY_DEFINITIONS.get(identifier);

        EntityType parent = bedrock == null ? VanillaLookalikes.parent(entityClass) : null;
        EntityTypeDefinition<?> parentDefinition = parent == null ? null : GeyserEntityType.of(parent).definition().orElse(null);
        if (parentDefinition != null) {
            GeyserEntityType geyserType = new GeyserEntityType(identifier, parent);
            DEFINITIONS.put(geyserType, new VanillaEntityType(parentDefinition.factory(), geyserType, type.getWidth(), type.getHeight(),
                    parentDefinition.offset(), parentDefinition.defaultBedrockDefinition(), pad(parentDefinition.translators())));
            return geyserType;
        }

        EntityFactory<?> factory = Entity::new;
        if (bedrock == null) {
            EntityType standIn = VanillaLookalikes.standIn(entityClass);
            bedrock = GeyserEntityType.of(standIn == null ? EntityType.ARMOR_STAND : standIn).definition().orElseThrow().defaultBedrockDefinition();
            factory = standIn == null ? CustomEntityTypes::invisible : factory;
        }

        // Mobs move and turn the way vanilla's do, rather than snapping to every packet the server sends. Just
        // use a giant as it's a mob entity
        boolean mob = Mob.class.isAssignableFrom(entityClass);
        GeyserEntityType geyserType = new GeyserEntityType(identifier, PLACEHOLDER);
        DEFINITIONS.put(geyserType, new VanillaEntityType(mob ? MobEntity::new : factory, geyserType, type.getWidth(), type.getHeight(), 0f, bedrock,
                pad(mob ? VanillaEntities.GIANT.translators() : List.of())));
        return geyserType;
    }

    // Pad with nulls so Geyser quietly skips the metadata ids mods add
    private static List<?> pad(List<?> translators) {
        List<Object> padded = new ArrayList<>(translators);
        padded.addAll(Collections.nCopies(255 - translators.size(), null));
        return padded;
    }

    // Players still have to be able to sit on an entity that looks like nothing in vanilla, such as a seat
    private static Entity invisible(EntitySpawnContext context) {
        Entity entity = new Entity(context);
        entity.setFlag(EntityFlag.INVISIBLE, true);
        return entity;
    }

    /**
     * Gets the definition of an entity type, including custom ones.
     *
     * @param type the entity type
     * @return the definition, or empty if there is none
     */
    public static Optional<EntityTypeDefinition<?>> definition(@NotNull GeyserEntityType type) {
        EntityTypeDefinition<?> custom = DEFINITIONS.get(type);
        return custom != null ? Optional.of(custom) : type.definition();
    }

    /**
     * Remembers the class of a custom entity, which its type doesn't know.
     *
     * @param entity the entity
     */
    public static void remember(@NotNull net.minecraft.world.entity.Entity entity) {
        CLASSES.putIfAbsent(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()), entity.getClass());
    }

    /**
     * Remembers the type of a custom entity sent to a player as a vanilla one, for platforms where
     * the packet can't carry it to Geyser.
     *
     * @param player the player the entity was sent to
     * @param entityId the entity's network id
     * @param javaTypeId the entity type's network id
     * @return the vanilla type to send the entity as
     */
    @NotNull
    public static net.minecraft.world.entity.EntityType<?> spawned(@NotNull UUID player, int entityId, int javaTypeId) {
        SPAWNS.put(new Spawn(player, entityId), javaTypeId);
        return BuiltInRegistries.ENTITY_TYPE.byId(vanillaType(javaTypeId).ordinal());
    }

    public static int javaTypeId(@NotNull UUID player, int entityId, @NotNull Object packet) {
        Integer spawned = SPAWNS.remove(new Spawn(player, entityId));
        if (spawned != null) {
            return spawned;
        }

        return packet instanceof JavaEntityTypeHolder holder ? holder.hydraulic$javaTypeId() : -1;
    }

    private record Spawn(UUID player, int entityId) {
    }
}
