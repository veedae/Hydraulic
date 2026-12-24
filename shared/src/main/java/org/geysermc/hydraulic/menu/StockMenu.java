package org.geysermc.hydraulic.menu;

import net.minecraft.core.BlockPos;
import org.geysermc.hydraulic.mixin.create.BigItemStackAccessor;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The menu of Create's stock keeper, in which players order items from a storage network.
 */
public interface StockMenu {
    /**
     * Remembers what can be ordered, which the server finds out after the menu was opened.
     *
     * @param ticker the position of the stock ticker
     * @param stock the items in the storage network
     */
    void hydraulic$setStock(@NotNull BlockPos ticker, @NotNull List<BigItemStackAccessor> stock);
}
