package org.geysermc.hydraulic.block;

import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The tints of a block or its item.
 *
 * @param layers the tint for each tint index
 * @param other the tint for every other tint index
 * @param guessed whether the block might not have the other tint
 */
public record BlockTints(@NotNull List<BlockTint> layers, @NotNull BlockTint other, boolean guessed) {
    /**
     * Gets the tint for a tint index. Many mods use vanilla models that have tint indexes
     * with coloured textures and never add a tint, so guessed tints aren't used for those.
     *
     * @param index the tint index
     * @param grayscale whether the texture is grayscale
     * @return the tint
     */
    @NotNull
    public BlockTint get(int index, boolean grayscale) {
        if (index < 0) {
            return BlockTint.NONE;
        } else if (index < this.layers.size()) {
            return this.layers.get(index);
        }

        return this.guessed && !grayscale ? BlockTint.NONE : this.other;
    }
}
