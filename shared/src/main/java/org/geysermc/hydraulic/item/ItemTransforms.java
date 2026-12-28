package org.geysermc.hydraulic.item;

import com.google.gson.annotations.SerializedName;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.geometry.ItemDisplayTransforms;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.ItemTransform;

import java.util.Map;

/**
 * How a geometry is shown as an item, which PackConverter doesn't have any fields for.
 *
 * @see <a href="https://learn.microsoft.com/en-us/minecraft/creator/reference/content/blockreference/examples/itemdisplaytransforms">Item Display Transforms</a>
 */
public final class ItemTransforms extends ItemDisplayTransforms {
    // The limits on Bedrock
    private static final float MAX_ROTATION = 360;
    private static final float MAX_SCALE = 4;

    @SerializedName("gui")
    private final Transform gui;
    @SerializedName("ground")
    private final Transform ground;
    @SerializedName("fixed")
    private final Transform fixed;
    @SerializedName("head")
    private final Transform head;
    @SerializedName("firstperson_righthand")
    private final Transform firstPersonRightHand;
    @SerializedName("firstperson_lefthand")
    private final Transform firstPersonLeftHand;
    @SerializedName("thirdperson_righthand")
    private final Transform thirdPersonRightHand;
    @SerializedName("thirdperson_lefthand")
    private final Transform thirdPersonLeftHand;

    /**
     * Creates the transforms for a Java model.
     *
     * @param display the display transforms of the model
     */
    public ItemTransforms(@NotNull Map<ItemTransform.Type, ItemTransform> display) {
        // By default, Bedrock changes the scale to fit the slot
        this.gui = Transform.of(display.get(ItemTransform.Type.GUI), false);
        this.ground = Transform.of(display.get(ItemTransform.Type.GROUND), null);
        this.fixed = Transform.of(display.get(ItemTransform.Type.FIXED), null);
        this.head = Transform.of(display.get(ItemTransform.Type.HEAD), null);
        this.firstPersonRightHand = Transform.of(display.get(ItemTransform.Type.FIRSTPERSON_RIGHTHAND), null);
        this.firstPersonLeftHand = Transform.of(display.get(ItemTransform.Type.FIRSTPERSON_LEFTHAND), null);
        this.thirdPersonRightHand = Transform.of(display.get(ItemTransform.Type.THIRDPERSON_RIGHTHAND), null);
        this.thirdPersonLeftHand = Transform.of(display.get(ItemTransform.Type.THIRDPERSON_LEFTHAND), null);
    }

    private record Transform(
            @SerializedName("rotation") float[] rotation,
            @SerializedName("translation") float[] translation,
            @SerializedName("scale") float[] scale,
            @SerializedName("fit_to_frame") Boolean fitToFrame
    ) {
        private static Transform of(@Nullable ItemTransform transform, @Nullable Boolean fitToFrame) {
            if (transform == null) {
                transform = ItemTransform.transform().build();
            }

            return new Transform(
                    clamp(transform.rotation(), -MAX_ROTATION, MAX_ROTATION),
                    clamp(transform.translation(), ItemTransform.MIN_TRANSLATION, ItemTransform.MAX_TRANSLATION),
                    clamp(transform.scale(), 0, MAX_SCALE),
                    fitToFrame
            );
        }

        private static float[] clamp(Vector3Float vector, float min, float max) {
            return new float[] { Math.clamp(vector.x(), min, max), Math.clamp(vector.y(), min, max), Math.clamp(vector.z(), min, max) };
        }
    }
}
