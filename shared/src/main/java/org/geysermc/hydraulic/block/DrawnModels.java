package org.geysermc.hydraulic.block;

import net.kyori.adventure.key.Key;
import net.minecraft.resources.Identifier;
import org.geysermc.hydraulic.renderer.DrawnCube;
import org.geysermc.hydraulic.util.ImageUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.ItemTransform;
import team.unnamed.creative.model.ModelTexture;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Makes models of what the renderer of a block draws. States that only turn the block share one, as each needs its own
 * geometry otherwise.
 */
final class DrawnModels {
    private static final float PRECISION = 1000;
    // Moves cubes that are drawn over the same ones as others in front of those
    private static final float LAYER_DISTANCE = 0.01f;

    private final Key block;
    private final Map<ItemTransform.Type, ItemTransform> display;
    // The rounded corners of a model -> the model
    private final Map<List<Integer>, DrawnModel> models = new HashMap<>();

    /**
     * @param block the key of the block
     * @param display how the block is shown as an item
     */
    DrawnModels(@NotNull Key block, @NotNull Map<ItemTransform.Type, ItemTransform> display) {
        this.block = block;
        this.display = display;
    }

    /**
     * Gets the model of a state.
     *
     * @param cubes what the renderer drew
     * @param particle the texture of the block's particles, or null to use one of those that were drawn
     * @return the model
     */
    @NotNull
    DrawnModel get(@NotNull List<DrawnCube> cubes, @Nullable ModelTexture particle) {
        for (int turns = 0; turns < 4; turns++) {
            DrawnModel known = this.models.get(corners(cubes, turns));
            if (known != null) {
                return new DrawnModel(known.model(), known.tints(), new ModelRotation(0, (4 - turns) % 4 * 90, 0, false));
            }
        }

        DrawnModel added = this.create(cubes, particle);
        this.models.put(corners(cubes, 0), added);
        return added;
    }

    private DrawnModel create(List<DrawnCube> cubes, ModelTexture particle) {
        List<BlockTint> tints = new ArrayList<>();
        List<Identifier> textures = new ArrayList<>();
        Map<List<Vector3Float>, Integer> layers = new HashMap<>();
        List<Element> elements = new ArrayList<>();
        for (DrawnCube cube : cubes) {
            if (!textures.contains(cube.texture())) {
                textures.add(cube.texture());
            }

            BlockTint tint = new BlockTint(null, cube.color());
            if (cube.color() != ImageUtil.UNTINTED && !tints.contains(tint)) {
                tints.add(tint);
            }

            Element element = CubeBaker.bake(cube, String.valueOf(textures.indexOf(cube.texture())), cube.color() == ImageUtil.UNTINTED ? ElementFace.DEFAULT_TINT_INDEX : tints.indexOf(tint));
            if (element != null) {
                Vector3Float angles = element.rotation() == null ? Vector3Float.ZERO : element.rotation().rotation();
                int layer = layers.merge(List.of(element.from(), element.to(), angles), 1, Integer::sum) - 1;
                elements.add(layer == 0 ? element : grow(element, layer * LAYER_DISTANCE));
            }
        }

        Map<String, ModelTexture> slots = new HashMap<>();
        for (int i = 0; i < textures.size(); i++) {
            slots.put(String.valueOf(i), ModelTexture.ofKey(Key.key(textures.get(i).toString())));
        }

        slots.put(BlockModel.PARTICLE, particle == null ? slots.get("0") : particle);

        Key key = Key.key(this.block.namespace(), "drawn/" + this.block.value() + (this.models.isEmpty() ? "" : "_" + this.models.size()));
        BlockModel model = new BlockModel(key, key, elements, slots, false, this.display);
        return new DrawnModel(model, new BlockTints(tints, BlockTint.NONE, false), ModelRotation.NONE);
    }

    private static Element grow(Element element, float distance) {
        Vector3Float offset = new Vector3Float(distance, distance, distance);
        return element.toBuilder()
                .from(ElementBaker.clamp(element.from().subtract(offset)))
                .to(ElementBaker.clamp(element.to().add(offset)))
                .build();
    }

    /**
     * Gets everything that makes a model look different.
     *
     * @param turns how many quarter turns to turn it by first
     */
    private static List<Integer> corners(List<DrawnCube> cubes, int turns) {
        Matrix4f turn = new Matrix4f().rotateAroundLocal(new Quaternionf().rotationY((float) Math.toRadians(-90 * turns)), 0.5f, 0.5f, 0.5f);
        List<Integer> corners = new ArrayList<>();
        for (DrawnCube cube : cubes) {
            corners.add(cube.texture().hashCode());
            corners.add(cube.color());
            Matrix4f pose = turn.mul(cube.pose(), new Matrix4f());
            for (DrawnCube.Face face : cube.faces()) {
                for (DrawnCube.Corner corner : face.corners()) {
                    Vector3f position = pose.transformPosition(corner.position(), new Vector3f());
                    for (float value : new float[] {position.x, position.y, position.z, corner.u(), corner.v()}) {
                        corners.add(Math.round(value * PRECISION));
                    }
                }
            }
        }
        return corners;
    }

    /**
     * What a renderer draws for a state.
     *
     * @param model the model
     * @param tints the tints of the model
     * @param rotation how the model is rotated
     */
    record DrawnModel(@NotNull BlockModel model, @NotNull BlockTints tints, @NotNull ModelRotation rotation) {
    }
}
