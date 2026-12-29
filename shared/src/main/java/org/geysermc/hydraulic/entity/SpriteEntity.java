package org.geysermc.hydraulic.entity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.geysermc.conduit.VirtualMachine;
import org.geysermc.hydraulic.entity.runtime.ValueEvaluator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;

/**
 * A modded entity type that is drawn without a model, such as a thrown item or a seat.
 *
 * @param id the entity type's identifier
 * @param item the item it looks like, or null if it's invisible
 * @param scale how large the item is, where one is the size of a snowball
 */
record SpriteEntity(@NotNull Identifier id, @Nullable Item item, float scale) {
    private static final String GET_DEFAULT_ITEM = "getDefaultItem";

    /**
     * Reads an entity from its renderer.
     *
     * @param vm the machine the mod was scanned with
     * @param id the entity type's identifier
     * @param entityClass the class of the entity, or null if it isn't known
     * @param renderer the renderer
     * @param shownItems gets the item an entity type is drawn as from what its renderer asks it for, or null if it has none
     * @return the entity, or null if its renderer draws something else
     */
    @Nullable
    static SpriteEntity read(@NotNull VirtualMachine vm, @NotNull Identifier id, @Nullable String entityClass, @NotNull RendererSummary renderer, @NotNull BiFunction<Identifier, Value, Item> shownItems) {
        if (renderer.drawsNothing()) {
            return new SpriteEntity(id, null, 0);
        }

        Value shown = renderer.shownItem();
        Float scale = renderer.itemScale();
        if (scale == null && (shown != null || ThrowableItemProjectile.class.isAssignableFrom(EntityClasses.load(entityClass)))) {
            scale = 1f; // Whatever the renderer does with it, the item is still what the entity looks like
        } else if (scale == null) {
            return null;
        }

        Item item = defaultItem(vm, entityClass);
        if (item == null) {
            item = shownItems.apply(id, shown);
        }
        if (item == null) {
            // What is thrown can depend on the entity, but then there is often an item with the same name
            item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        }
        return item == null ? null : new SpriteEntity(id, item, scale);
    }

    @Nullable
    private static Item defaultItem(@NotNull VirtualMachine vm, @Nullable String entityClass) {
        Summary summary = entityClass == null ? null : vm.summarize(entityClass, GET_DEFAULT_ITEM, null);
        if (summary == null || summary.returned() == null) {
            return null;
        }

        try {
            return new ValueEvaluator().evaluate(summary.returned(), vm) instanceof Item item && item != Items.AIR ? item : null;
        } catch (RuntimeException | LinkageError e) {
            return null; // Depends on the entity
        }
    }
}
