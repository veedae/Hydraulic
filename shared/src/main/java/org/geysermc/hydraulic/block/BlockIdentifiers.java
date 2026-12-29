package org.geysermc.hydraulic.block;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;

/**
 * Names blocks on Bedrock. They have the same names as on Java where possible.
 */
public final class BlockIdentifiers {
    private static final String INVENTORY_SUFFIX = "_inventory";

    /**
     * Gets the Bedrock identifier of a block.
     *
     * @param block the block
     * @return the identifier
     */
    @NotNull
    public static Identifier of(@NotNull Block block) {
        return validate(BuiltInRegistries.BLOCK.getKey(block));
    }

    /**
     * Gets the identifier of the block that is only used to show an item.
     *
     * @param item the item
     * @return the identifier
     */
    @NotNull
    public static Identifier inInventory(@NotNull Item item) {
        return validate(BuiltInRegistries.ITEM.getKey(item).withSuffix(INVENTORY_SUFFIX));
    }

    private static Identifier validate(Identifier identifier) {
        // Geyser doesn't allow these, e.g. 1k_crafting_storage
        return Character.isDigit(identifier.getPath().charAt(0)) ? identifier.withPrefix("_") : identifier;
    }
}
