package org.geysermc.hydraulic.item;

import net.kyori.adventure.key.Key;
import net.minecraft.resources.Identifier;
import org.geysermc.hydraulic.util.ImageUtil;
import org.geysermc.pack.bedrock.resource.BedrockResourcePack;
import org.geysermc.pack.bedrock.resource.animations.ActorAnimation;
import org.geysermc.pack.bedrock.resource.animations.actoranimation.Animations;
import org.geysermc.pack.bedrock.resource.attachables.Attachable;
import org.geysermc.pack.bedrock.resource.attachables.Attachables;
import org.geysermc.pack.bedrock.resource.attachables.attachable.Description;
import org.geysermc.pack.bedrock.resource.attachables.attachable.description.Scripts;
import org.geysermc.pack.bedrock.resource.models.entity.ModelEntity;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.Geometry;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.geometry.Bones;
import org.geysermc.pack.converter.pipeline.ConversionContext;
import org.geysermc.pack.converter.type.model.ModelConverter;
import org.geysermc.pack.converter.util.LogListener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.model.ModelTexture;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Shows an item with a 3D model in the hands and on the head of players, where Bedrock would only show its icon.
 */
final class HeldItem {
    private static final String BONE = "item";

    private static final Map<String, String> MATERIALS = Map.of(
            "default", "entity_alphatest",
            "enchanted", "entity_alphatest_glint"
    );

    private HeldItem() {
    }

    /**
     * Adds the model of an item to a pack.
     *
     * @param pack the pack
     * @param item the item
     * @param model the stitched model of the item
     * @param textures gets the image of a texture, or null if there is none
     * @param logListener the log of the conversion
     */
    static void add(@NotNull BedrockResourcePack pack, @NotNull Identifier item, @NotNull Model model,
                    @NotNull Function<ModelTexture, @Nullable BufferedImage> textures, @NotNull LogListener logListener) throws Exception {
        TextureAtlas atlas = TextureAtlas.of(model, textures);
        if (atlas == null) {
            return;
        }

        String name = item.getNamespace() + "/held_" + item.getPath().replace('/', '_');
        String texture = "textures/items/" + name;
        String animation = "animation." + name.replace('/', '.') + ".";
        pack.addExtraFile(ImageUtil.toPng(atlas.image()), texture + ".png");

        Key key = Key.key(name.replace('/', ':'));
        ModelEntity entity = new ModelConverter(true)
                .convert(atlas.model().toBuilder().key(key).build(), new ConversionContext(item.toString(), logListener)).model();
        Geometry geometry = entity.geometry().getFirst();
        hold(geometry);
        pack.addEntityModel(entity, name + ".json");

        Map<String, Animations> poses = new LinkedHashMap<>();
        Map<String, String> names = new LinkedHashMap<>();
        List<Map<String, String>> conditions = new ArrayList<>();
        for (ItemView view : ItemView.ALL) {
            poses.put(animation + view.name(), view.pose(model.display(), BONE));
            names.put(view.name(), animation + view.name());
            conditions.add(Map.of(view.name(), view.condition()));
        }
        ActorAnimation animations = new ActorAnimation();
        animations.formatVersion("1.8.0");
        animations.animations(poses);
        pack.addAnimation(animations, "animations/" + name + ".json");

        Scripts scripts = new Scripts();
        scripts.animate(conditions);

        Description description = new Description();
        description.identifier(item.toString());
        description.materials(MATERIALS);
        description.textures(Map.of("default", texture, "enchanted", "textures/misc/enchanted_item_glint"));
        description.geometry(Map.of("default", geometry.description().identifier()));
        description.animations(names);
        description.scripts(scripts);
        description.renderControllers(new String[] { "controller.render.item_default" });

        Attachable attachable = new Attachable();
        attachable.description(description);
        Attachables attachables = new Attachables();
        attachables.formatVersion("1.10.0");
        attachables.attachable(attachable);
        pack.addAttachable(attachables, "attachables/" + name + ".json");
    }

    // Puts all parts of a model on one bone, that follows the hand or head the item is in
    private static void hold(Geometry geometry) {
        for (Bones part : geometry.bones()) {
            part.parent(BONE);
        }

        Bones bone = new Bones();
        bone.name(BONE);
        bone.pivot(ItemView.PIVOT);
        bone.binding("q.item_slot_to_bone_name(c.item_slot)");
        List<Bones> bones = new ArrayList<>(List.of(bone));
        bones.addAll(geometry.bones());
        geometry.bones(bones);
    }
}
