package org.geysermc.hydraulic.block;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.blockstate.Variant;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementRotation;
import team.unnamed.creative.model.Model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Finds out how the model of an item has to be turned and moved to be in the same place as the block.
 */
final class ItemAligner {
    // Items can have slightly different sizes to keep their textures from flickering
    private static final float MAX_DIFFERENCE = 0.3f;
    // How much of the block has to be in the item to be sure that it's the same thing
    private static final float MIN_SHARED = 0.75f;
    private static final Vector3Float BLOCK_CENTER = new Vector3Float(8, 8, 8);

    private ItemAligner() {
    }

    /**
     * Finds the elements that only the item has.
     *
     * @param block the stitched model of the block
     * @param item the stitched model of the item
     * @param known the elements in any of the models of the block, which can be for its other half or another state
     * @return the elements, in the place they have on the block, or an empty list if the models are too different
     */
    @NotNull
    static List<Element> missingElements(@NotNull Model block, @NotNull Model item, @NotNull List<Element> known) {
        Element largest = block.elements().stream().max(Comparator.comparing(ItemAligner::size)).orElseThrow();
        List<Element> best = List.of();
        long mostShared = 0;
        for (List<Element> turned : turns(item)) {
            for (Element candidate : turned) {
                Vector3Float offset = largest.from().subtract(candidate.from());
                if (!isSame(largest, move(candidate, offset))) {
                    continue;
                }

                List<Element> moved = turned.stream().map(element -> move(element, offset)).toList();
                long shared = block.elements().stream().filter(element -> moved.stream().anyMatch(other -> isSame(other, element))).count();
                if (shared > mostShared) {
                    best = moved;
                    mostShared = shared;
                }
            }
            if (mostShared == block.elements().size()) {
                break;
            }
        }

        if (mostShared < block.elements().size() * MIN_SHARED) {
            return List.of();
        }
        return best.stream().filter(element -> known.stream().noneMatch(other -> isSameInAnyBlock(other, element))).toList();
    }

    /**
     * Gets the elements of a model in every direction it can be turned in, starting with the original one.
     */
    private static List<List<Element>> turns(Model model) {
        List<List<Element>> turns = new ArrayList<>();
        Model filled = DefaultUvs.fill(model);
        for (int x = 0; x < 360; x += 90) {
            for (int y = 0; y < 360; y += 90) {
                turns.add(RotationBaker.bake(filled, x, y));
            }
        }

        // The ones that X and Y alone can't reach
        Model sideways = filled.toBuilder().elements(RotationBaker.bake(filled, 0, 90)).build();
        for (int x = 90; x < 360; x += 180) {
            for (int y = 0; y < 360; y += 90) {
                turns.add(RotationBaker.bake(sideways, x, y));
            }
        }
        return turns;
    }

    private static float size(Element element) {
        Vector3Float size = element.to().subtract(element.from());
        return size.x() + size.y() + size.z();
    }

    private static Element move(Element element, Vector3Float offset) {
        ElementRotation tilt = element.rotation();
        return element.toBuilder()
                .from(element.from().add(offset))
                .to(element.to().add(offset))
                .rotation(tilt == null ? null : new ElementRotation(tilt.origin().add(offset), tilt.rotation(), tilt.rescale()))
                .build();
    }

    /**
     * Checks if elements are the same, even if they are one or more whole blocks away from each other.
     */
    private static boolean isSameInAnyBlock(Element a, Element b) {
        Vector3Float distance = a.from().subtract(b.from());
        return isSame(a, move(b, new Vector3Float(wholeBlocks(distance.x()), wholeBlocks(distance.y()), wholeBlocks(distance.z()))));
    }

    private static float wholeBlocks(float distance) {
        return Math.round(distance / 16) * 16;
    }

    private static boolean isSame(Element a, Element b) {
        return isClose(a.from(), b.from()) && isClose(a.to(), b.to()) && isClose(tilt(a), tilt(b));
    }

    private static Vector3Float tilt(Element element) {
        return element.rotation() == null ? Vector3Float.ZERO : element.rotation().rotation();
    }

    private static boolean isClose(Vector3Float a, Vector3Float b) {
        return Math.abs(a.x() - b.x()) < MAX_DIFFERENCE && Math.abs(a.y() - b.y()) < MAX_DIFFERENCE && Math.abs(a.z() - b.z()) < MAX_DIFFERENCE;
    }

    /**
     * Turns an item the way the block is, for blocks that don't have a model to compare it with.
     *
     * @param item the stitched model of the item
     * @param state the state of the block
     * @param shape the outline of the block in that state
     * @return the item as a variant of the block
     */
    @NotNull
    static Variant turn(@NotNull Model item, @NotNull BlockState state, @NotNull VoxelShape shape) {
        Vector3Float from = item.elements().stream().map(Element::from).reduce(ItemAligner::min).orElseThrow();
        Vector3Float to = item.elements().stream().map(Element::to).reduce(ItemAligner::max).orElseThrow();
        AABB outline = shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds();

        // For outlines that look the same from every side
        Variant best = usualTurn(state).model(item.key()).build();
        double bestOverlap = overlap(outline, from, to, best);
        for (int x = 0; x < 360; x += 90) {
            for (int y = 0; y < 360; y += 90) {
                Variant turned = best.toBuilder().x(x).y(y).build();
                double overlap = overlap(outline, from, to, turned);
                if (overlap > bestOverlap + 0.01) {
                    best = turned;
                    bestOverlap = overlap;
                }
            }
        }
        return best;
    }

    /**
     * Gets how blocks with the same properties are turned in vanilla.
     *
     * @param state the state of the block
     * @return a variant with the turn, which still needs a model
     */
    @NotNull
    static Variant.Builder usualTurn(@NotNull BlockState state) {
        Variant.Builder variant = Variant.builder();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            variant.y((int) state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite().toYRot());
        } else if (state.hasProperty(BlockStateProperties.AXIS)) {
            switch (state.getValue(BlockStateProperties.AXIS)) {
                case X -> variant.x(90).y(90);
                case Z -> variant.x(90);
                default -> { } // Already upright
            }
        }
        return variant;
    }

    /**
     * Gets how much of the outline and the turned item is in both of them, from 0 to 1.
     */
    private static double overlap(AABB outline, Vector3Float from, Vector3Float to, Variant turn) {
        Vector3Float a = UvLockBaker.rotate(from, BLOCK_CENTER, turn.x() / 90, turn.y() / 90).divide(16);
        Vector3Float b = UvLockBaker.rotate(to, BLOCK_CENTER, turn.x() / 90, turn.y() / 90).divide(16);
        AABB item = new AABB(a.x(), a.y(), a.z(), b.x(), b.y(), b.z());
        double shared = outline.intersects(item) ? volume(outline.intersect(item)) : 0;
        return shared / (volume(outline) + volume(item) - shared);
    }

    private static double volume(AABB box) {
        return box.getXsize() * box.getYsize() * box.getZsize();
    }

    private static Vector3Float min(Vector3Float a, Vector3Float b) {
        return new Vector3Float(Math.min(a.x(), b.x()), Math.min(a.y(), b.y()), Math.min(a.z(), b.z()));
    }

    private static Vector3Float max(Vector3Float a, Vector3Float b) {
        return new Vector3Float(Math.max(a.x(), b.x()), Math.max(a.y(), b.y()), Math.max(a.z(), b.z()));
    }
}
