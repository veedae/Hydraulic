package org.geysermc.hydraulic.entity;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The classes custom entity types create, as found when scanning their mods.
 */
final class EntityClasses {
    private static final Map<Identifier, String> CLASSES = new ConcurrentHashMap<>();

    private EntityClasses() {
    }

    /**
     * Remembers the class an entity type creates.
     *
     * @param type the entity type
     * @param entityClass the name of the class its entities are made from
     */
    static void remember(@NotNull Identifier type, @NotNull String entityClass) {
        CLASSES.put(type, entityClass);
    }

    /**
     * Gets the class an entity type creates.
     *
     * @param type the entity type
     * @return the class, or the one every entity extends if it isn't known
     */
    @NotNull
    static Class<?> of(@NotNull Identifier type) {
        return load(CLASSES.get(type));
    }

    /**
     * Loads the class of an entity.
     *
     * @param name the name of the class, or null if it isn't known
     * @return the class, or the one every entity extends if it can't be loaded
     */
    @NotNull
    static Class<?> load(@Nullable String name) {
        if (name != null) {
            try {
                return Class.forName(name.replace('/', '.'), false, EntityClasses.class.getClassLoader());
            } catch (ClassNotFoundException | LinkageError e) {
                // Treated like any other entity
            }
        }

        return Entity.class;
    }
}
