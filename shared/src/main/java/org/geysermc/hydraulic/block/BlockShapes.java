package org.geysermc.hydraulic.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.geysermc.geyser.api.block.custom.component.BoxComponent;
import org.geysermc.geyser.api.block.custom.nonvanilla.JavaBoundingBox;
import org.geysermc.hydraulic.util.SingletonBlockGetter;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Converts the shapes of Java blocks into boxes.
 * <p>
 * Bedrock rotates the boxes of a block along with its geometry, so the rotation of
 * the geometry has to be undone to get the same boxes as on Java.
 */
public final class BlockShapes {
    // The most collision boxes Bedrock allows for a block
    private static final int MAX_COLLISION_BOXES = 16;
    // Collision boxes can go up to 1.5 blocks tall (e.g. fences), while the selection box has to stay within the block
    private static final double MAX_COLLISION_HEIGHT = 1.5;
    // Rounds to a fraction of a pixel floats can represent exactly, as Geyser rejects boxes that are slightly too large
    private static final float ROUNDING = 256;

    /**
     * Gets the box that is outlined when looking at a block. Bedrock only allows a single one.
     *
     * @param state the state of the block
     * @param rotX the X rotation of the block's geometry
     * @param rotY the Y rotation of the block's geometry
     * @return the box
     */
    @NotNull
    public static BoxComponent selectionBox(@NotNull BlockState state, int rotX, int rotY) {
        VoxelShape shape = shape(state, BlockState::getShape);
        return shape.isEmpty() ? BoxComponent.emptyBox() : box(unrotate(shape.bounds(), rotX, rotY), 1);
    }

    /**
     * Gets the boxes that players collide with.
     *
     * @param state the state of the block
     * @param rotX the X rotation of the block's geometry
     * @param rotY the Y rotation of the block's geometry
     * @return the boxes, which is a single empty one if players can walk through the block
     */
    @NotNull
    public static List<BoxComponent> collisionBoxes(@NotNull BlockState state, int rotX, int rotY) {
        List<BoxComponent> boxes = simplify(shape(state, BlockState::getCollisionShape).toAabbs()).stream()
                .map(box -> box(unrotate(box, rotX, rotY), MAX_COLLISION_HEIGHT))
                .filter(box -> !box.isEmpty())
                .distinct()
                .toList();
        return boxes.isEmpty() ? List.of(BoxComponent.emptyBox()) : boxes;
    }

    /**
     * Gets the boxes that Geyser uses to work out what players collide with on Java.
     *
     * @param state the state of the block
     * @return the boxes
     */
    @NotNull
    public static List<JavaBoundingBox> javaBoxes(@NotNull BlockState state) {
        return shape(state, BlockState::getCollisionShape).toAabbs().stream()
                .map(box -> new JavaBoundingBox(
                        box.getCenter().x(), box.getCenter().y(), box.getCenter().z(),
                        box.getXsize(), box.getYsize(), box.getZsize()
                ))
                .toList();
    }

    private static VoxelShape shape(BlockState state, ShapeGetter getter) {
        try {
            return getter.get(state, new SingletonBlockGetter(state), BlockPos.ZERO);
        } catch (Exception | LinkageError | StackOverflowError e) {
            return Shapes.block(); // Needs to be in an actual level, e.g. for a block entity, or on a client
        }
    }

    /**
     * Combines boxes until there are few enough for Bedrock, starting with the ones that make the least difference.
     */
    static List<AABB> simplify(@NotNull List<AABB> shape) {
        List<AABB> boxes = new ArrayList<>(shape);
        while (boxes.size() > MAX_COLLISION_BOXES) {
            int first = 0;
            int second = 1;
            double least = Double.MAX_VALUE;
            for (int i = 0; i < boxes.size(); i++) {
                for (int j = i + 1; j < boxes.size(); j++) {
                    double added = volume(boxes.get(i).minmax(boxes.get(j))) - volume(boxes.get(i)) - volume(boxes.get(j));
                    if (added < least) {
                        first = i;
                        second = j;
                        least = added;
                    }
                }
            }

            boxes.set(first, boxes.get(first).minmax(boxes.remove(second)));
        }

        return boxes;
    }

    private static double volume(AABB box) {
        return box.getXsize() * box.getYsize() * box.getZsize();
    }

    private static BoxComponent box(AABB box, double maxHeight) {
        float minX = pixels(box.minX, 1);
        float minY = pixels(box.minY, maxHeight);
        float minZ = pixels(box.minZ, 1);
        float maxX = pixels(box.maxX, 1);
        float maxY = pixels(box.maxY, maxHeight);
        float maxZ = pixels(box.maxZ, 1);

        // Bedrock's X axis goes the other way
        return new BoxComponent(8 - maxX, minY, minZ - 8, maxX - minX, maxY - minY, maxZ - minZ);
    }

    private static float pixels(double value, double max) {
        return Math.round(Math.clamp(value, 0, max) * 16 * ROUNDING) / ROUNDING;
    }

    /**
     * Applies the inverse of a Java blockstate variant rotation to a box.
     * Java applies X then Y, so we undo Y first, then X.
     */
    private static AABB unrotate(AABB box, int rotX, int rotY) {
        int yTurns = Math.floorMod(rotY / 90, 4);
        for (int i = 0; i < yTurns; i++) {
            // Inverse of Java's Y+90 (x, z) -> (1 - z, x)
            box = new AABB(box.minZ, box.minY, 1 - box.maxX, box.maxZ, box.maxY, 1 - box.minX);
        }

        int xTurns = Math.floorMod(rotX / 90, 4);
        for (int i = 0; i < xTurns; i++) {
            // Inverse of Java's X+90 (y, z) -> (z, 1 - y)
            box = new AABB(box.minX, 1 - box.maxZ, box.minY, box.maxX, 1 - box.minZ, box.maxY);
        }

        return box;
    }

    @FunctionalInterface
    private interface ShapeGetter {
        VoxelShape get(BlockState state, BlockGetter level, BlockPos pos);
    }
}
