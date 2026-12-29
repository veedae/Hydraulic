package org.geysermc.hydraulic.entity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.geysermc.hydraulic.HydraulicImpl;
import org.geysermc.hydraulic.renderer.RendererLevel;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Finds the items that entities are drawn as, by making one of them that isn't added to any world.
 */
final class ThrownItems {
    private final HydraulicImpl hydraulic;
    private final Logger logger;

    /**
     * @param hydraulic the Hydraulic instance
     * @param logger the logger
     */
    ThrownItems(@NotNull HydraulicImpl hydraulic, @NotNull Logger logger) {
        this.hydraulic = hydraulic;
        this.logger = logger;
    }

    /**
     * Gets the item an entity is drawn as.
     *
     * @param id the entity type's identifier
     * @return the item, or null if the entity has none
     */
    @Nullable
    Item get(@NotNull Identifier id) {
        try {
            RendererLevel level = new RendererLevel(this.hydraulic.server());
            if (BuiltInRegistries.ENTITY_TYPE.getValue(id).create(level, EntitySpawnReason.LOAD) instanceof ItemSupplier supplier) {
                Item item = supplier.getItem().getItem();
                return item == Items.AIR ? null : item;
            }
        } catch (RuntimeException | LinkageError e) {
            this.logger.debug("Could not make a {} to get its item", id, e);
        }

        return null;
    }
}
