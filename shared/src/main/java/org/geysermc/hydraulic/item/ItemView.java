package org.geysermc.hydraulic.item;

import org.geysermc.pack.bedrock.resource.animations.actoranimation.Animations;
import org.geysermc.pack.bedrock.resource.animations.actoranimation.animations.Bones;
import org.geysermc.pack.bedrock.resource.animations.actoranimation.animations.bones.Position;
import org.geysermc.pack.bedrock.resource.animations.actoranimation.animations.bones.Rotation;
import org.geysermc.pack.bedrock.resource.animations.actoranimation.animations.bones.Scale;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.ItemTransform;

import java.util.List;
import java.util.Map;

/**
 * A way to see an item with a 3D model.
 *
 * @param name the name of its animation
 * @param condition when an item is seen like this, in Molang
 * @param base where Java has an item without a transform, compared to the bone of its slot
 * @param type the transform of the model that is used
 * @param mirrored if this is a left hand, which is a mirrored right hand
 */
record ItemView(@NotNull String name, @NotNull String condition, @NotNull Matrix4f base, @NotNull ItemTransform.Type type, boolean mirrored) {
    /**
     * The middle of a model in Bedrock's geometry, which items turn around.
     */
    static final float[] PIVOT = { 0, 8, 0 };

    // Bedrock has a held model 24 pixels above its bone. These include the way Java turns an item before its own transform
    private static final Matrix4f THIRD_PERSON = new Matrix4f().translation(0, 13, -3).rotateX(radians(-90));
    // The same as in java2bedrock.sh, as it depends on how Bedrock animates the arm
    private static final Matrix4f FIRST_PERSON = new Matrix4f().translation(-4, 10, 4)
            .rotateZYX(radians(-40), radians(-60), radians(-90)).scale(1.5f);
    private static final Matrix4f HEAD = new Matrix4f().translation(0, 20, 0).scale(0.625f);

    static final List<ItemView> ALL = List.of(
            new ItemView("third_person_main_hand", "c.item_slot == 'main_hand' && !c.is_first_person",
                    THIRD_PERSON, ItemTransform.Type.THIRDPERSON_RIGHTHAND, false),
            new ItemView("third_person_off_hand", "c.item_slot == 'off_hand' && !c.is_first_person",
                    THIRD_PERSON, ItemTransform.Type.THIRDPERSON_LEFTHAND, true),
            new ItemView("first_person_main_hand", "c.item_slot == 'main_hand' && c.is_first_person",
                    FIRST_PERSON, ItemTransform.Type.FIRSTPERSON_RIGHTHAND, false),
            new ItemView("first_person_off_hand", "c.item_slot == 'off_hand' && c.is_first_person",
                    FIRST_PERSON, ItemTransform.Type.FIRSTPERSON_LEFTHAND, true),
            new ItemView("head", "c.item_slot == 'head'", HEAD, ItemTransform.Type.HEAD, false)
    );

    /**
     * Gets the animation that puts an item where Java has it.
     *
     * @param display the transforms of the model
     * @param bone the bone of the model
     * @return the animation
     */
    @NotNull
    Animations pose(@NotNull Map<ItemTransform.Type, ItemTransform> display, @NotNull String bone) {
        ItemTransform transform = this.transform(display);
        Vector3Float move = transform.translation();
        Vector3Float turn = transform.rotation();
        int side = this.mirrored ? -1 : 1;
        Matrix4f pose = new Matrix4f(this.base)
                .translate(side * move.x(), move.y(), move.z())
                .rotateXYZ(radians(turn.x()), side * radians(turn.y()), side * radians(turn.z()))
                .scale(transform.scale().x(), transform.scale().y(), transform.scale().z());

        Vector3f translation = pose.getTranslation(new Vector3f());
        Vector3f angles = pose.normalize3x3(new Matrix3f()).getEulerAnglesZYX(new Vector3f()).mul((float) Math.toDegrees(1));
        Vector3f size = pose.getScale(new Vector3f());

        // Bedrock mirrors the X axis
        Position position = new Position();
        position.post(vector(-translation.x, translation.y, translation.z));
        Rotation rotation = new Rotation();
        rotation.post(vector(-angles.x, -angles.y, angles.z));
        Scale scale = new Scale();
        scale.post(vector(size.x, size.y, size.z));

        Bones pinned = new Bones();
        pinned.position(Map.of("0.0", position));
        pinned.rotation(Map.of("0.0", rotation));
        pinned.scale(Map.of("0.0", scale));
        Animations animation = new Animations();
        animation.loop(Boolean.TRUE);
        animation.bones(Map.of(bone, pinned));
        return animation;
    }

    // Models only need a transform for the right hand
    private ItemTransform transform(Map<ItemTransform.Type, ItemTransform> display) {
        ItemTransform none = ItemTransform.transform().build();
        return display.getOrDefault(this.type, switch (this.type) {
            case THIRDPERSON_LEFTHAND -> display.getOrDefault(ItemTransform.Type.THIRDPERSON_RIGHTHAND, none);
            case FIRSTPERSON_LEFTHAND -> display.getOrDefault(ItemTransform.Type.FIRSTPERSON_RIGHTHAND, none);
            default -> none;
        });
    }

    private static String[] vector(float x, float y, float z) {
        return new String[] { Float.toString(x), Float.toString(y), Float.toString(z) };
    }

    private static float radians(float degrees) {
        return (float) Math.toRadians(degrees);
    }
}
