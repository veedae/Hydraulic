package org.geysermc.hydraulic.block;

import net.minecraft.world.level.FoliageColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeafLitterBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.VineBlock;
import org.geysermc.hydraulic.item.ItemTints;
import org.geysermc.hydraulic.pack.ModAssets;
import org.geysermc.hydraulic.util.ImageUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.item.tint.ConstantTintSource;
import team.unnamed.creative.item.tint.GrassTintSource;
import team.unnamed.creative.item.tint.TintSource;

/**
 * How a texture of a block is tinted.
 *
 * @param method the Bedrock tint method if the colour depends on the biome, otherwise null
 * @param color the colour the texture is multiplied by, as {@code 0xRRGGBB}
 */
public record BlockTint(@Nullable String method, int color) {
    public static final BlockTint NONE = new BlockTint(null, ImageUtil.UNTINTED);

    private static final BlockTint GRASS = new BlockTint("grass", ImageUtil.UNTINTED);
    private static final BlockTint FOLIAGE = new BlockTint("default_foliage", ImageUtil.UNTINTED);
    private static final BlockTint DRY_FOLIAGE = new BlockTint("dry_foliage", ImageUtil.UNTINTED);
    private static final BlockTint BIRCH_FOLIAGE = new BlockTint("birch_foliage", ImageUtil.UNTINTED);
    private static final BlockTint EVERGREEN_FOLIAGE = new BlockTint("evergreen_foliage", ImageUtil.UNTINTED);

    /**
     * Gets the tint of a block from what its item is tinted with. Items use the default foliage colours for
     * blocks that depend on the biome, so those use the matching tint method.
     *
     * @param assets the assets of every mod
     * @param source the tint of the item
     * @return the tint
     */
    @NotNull
    public static BlockTint of(@NotNull ModAssets assets, @NotNull TintSource source) {
        return switch (source) {
            case GrassTintSource grass -> GRASS;
            case ConstantTintSource constant when constant.tint() == FoliageColor.FOLIAGE_DEFAULT -> FOLIAGE;
            case ConstantTintSource constant when constant.tint() == FoliageColor.FOLIAGE_BIRCH -> BIRCH_FOLIAGE;
            case ConstantTintSource constant when constant.tint() == FoliageColor.FOLIAGE_EVERGREEN -> EVERGREEN_FOLIAGE;
            default -> new BlockTint(null, ItemTints.color(assets, source));
        };
    }

    /**
     * Guesses the tint of a block, for when nothing else says what it is.
     *
     * @param block the block
     * @return the tint
     */
    @NotNull
    public static BlockTint guess(@NotNull Block block) {
        return switch (block) {
            case LeavesBlock leaves -> FOLIAGE;
            case VineBlock vine -> FOLIAGE;
            case LeafLitterBlock leafLitter -> DRY_FOLIAGE;
            default -> GRASS;
        };
    }
}
