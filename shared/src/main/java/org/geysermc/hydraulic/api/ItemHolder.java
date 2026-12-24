package org.geysermc.hydraulic.api;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * A block entity or an entity that shows items in the world, such as a conveyor belt. Bedrock can't run the code that
 * draws them, so Hydraulic shows them as items that lie there.
 *
 * <p>Mods can implement this on their block entity or entity.</p>
 */
public interface ItemHolder {
    /**
     * Gets the items to show. This is called often while a Bedrock player is close, so it should return the same
     * stacks for as long as it holds them.
     *
     * @return the items, by where they are in the world
     */
    @NotNull
    Map<ItemStack, Vec3> shownItems();
}
