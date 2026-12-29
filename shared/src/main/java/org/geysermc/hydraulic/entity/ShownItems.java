package org.geysermc.hydraulic.entity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.HydraulicImpl;
import org.geysermc.hydraulic.entity.runtime.ValueEvaluator;
import org.geysermc.hydraulic.renderer.RendererLevel;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Finds the items that entities are drawn as, by making one of them that isn't added to any world.
 */
final class ShownItems {
    private final HydraulicImpl hydraulic;
    private final Logger logger;

    /**
     * @param hydraulic the Hydraulic instance
     * @param logger the logger
     */
    ShownItems(@NotNull HydraulicImpl hydraulic, @NotNull Logger logger) {
        this.hydraulic = hydraulic;
        this.logger = logger;
    }

    /**
     * Gets the item an entity is drawn as.
     *
     * @param id the entity type's identifier
     * @param shown the item or block its renderer asks the entity for, or null if it doesn't
     * @return the item, or null if the entity has none
     */
    @Nullable
    Item get(@NotNull Identifier id, @Nullable Value shown) {
        try {
            RendererLevel level = new RendererLevel(this.hydraulic.server());
            Entity entity = BuiltInRegistries.ENTITY_TYPE.getValue(id).create(level, EntitySpawnReason.LOAD);
            Object drawn = entity instanceof ItemSupplier supplier ? supplier.getItem() : shown == null || entity == null ? null : new ValueEvaluator().evaluate(shown, entity);
            Item item = switch (drawn) {
                case ItemStack stack -> stack.getItem();
                case BlockState state -> state.getBlock().asItem();
                case null, default -> Items.AIR;
            };
            return item == Items.AIR ? null : item;
        } catch (RuntimeException | LinkageError e) {
            this.logger.debug("Could not make a {} to get its item", id, e);
        }

        return null;
    }
}
