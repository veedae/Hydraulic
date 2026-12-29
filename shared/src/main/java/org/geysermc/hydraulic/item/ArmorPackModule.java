package org.geysermc.hydraulic.item;

import com.google.auto.service.AutoService;
import com.google.common.collect.ImmutableMap;
import net.kyori.adventure.key.Key;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.Equippable;
import org.geysermc.hydraulic.pack.ModAssets;
import org.geysermc.hydraulic.pack.PackModule;
import org.geysermc.hydraulic.pack.context.PackPostProcessContext;
import org.geysermc.hydraulic.util.HydraulicKey;
import org.geysermc.hydraulic.util.ImageUtil;
import org.geysermc.pack.bedrock.resource.attachables.Attachable;
import org.geysermc.pack.bedrock.resource.attachables.Attachables;
import org.geysermc.pack.bedrock.resource.attachables.attachable.Description;
import org.geysermc.pack.bedrock.resource.attachables.attachable.description.Scripts;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.equipment.Equipment;
import team.unnamed.creative.equipment.EquipmentLayer;
import team.unnamed.creative.equipment.EquipmentLayerType;
import team.unnamed.creative.texture.Texture;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@AutoService(PackModule.class)
public class ArmorPackModule extends PackModule<ArmorPackModule> {
    private static final String ARMOR_TEXTURE_LOCATION = "entity/equipment/%s/%s";

    private static final Map<String, String> ATTACHABLE_MATERIALS = new HashMap<>() {
        {
            put("default", "armor");
            put("enchanted", "armor_enchanted");
        }
    };
    private static final Scripts ATTACHABLE_SCRIPTS = new Scripts();

    static {
        ATTACHABLE_SCRIPTS.parentSetup("variable.chest_layer_visible = 0.0;");
    }

    public ArmorPackModule() {
        this.postProcess(this::postProcess);
    }

    private void postProcess(@NotNull PackPostProcessContext<ArmorPackModule> context) {
        List<Item> armorItems = context.registryValues(BuiltInRegistries.ITEM).stream()
                .filter(item -> item.components().has(DataComponents.EQUIPPABLE) && item.components().get(DataComponents.EQUIPPABLE).assetId().isPresent())
                .toList();

        context.logger().info("Armor to convert: {} in mod {}", armorItems.size(), context.mod().id());

        for (Item armorItem : armorItems) {
            Equippable equippable = armorItem.components().get(DataComponents.EQUIPPABLE);

            EquipmentLayerType layerType = getEquipmentLayer(equippable.slot());
            if (layerType == null) {
                // This might be something else... lets just check
                Optional<HolderSet<EntityType<?>>> optionalEntityType = equippable.allowedEntities();
                if (optionalEntityType.isPresent()) {
                    HolderSet<EntityType<?>> entityTypeHolderSet = optionalEntityType.get();

                    if (entityTypeHolderSet.contains(BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(EntityTypes.HORSE))) {
                        layerType = EquipmentLayerType.HORSE_BODY;
                    } else if (entityTypeHolderSet.contains(BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(EntityTypes.WOLF))) {
                        layerType = EquipmentLayerType.WOLF_BODY;
                    } else if (entityTypeHolderSet.contains(BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(EntityTypes.LLAMA))) {
                        layerType = EquipmentLayerType.LLAMA_BODY;
                    }
                }

                if (layerType == null) { // We recheck as above can change how things go
                    continue; // There is no layer we can give the bedrock currently, so we can skip this
                }
            }

            Identifier armorItemLocation = BuiltInRegistries.ITEM.getKey(armorItem);

            Identifier armorTextureLocation = equippable.assetId().map(ResourceKey::identifier).orElseThrow(); // Checked above to ensure all armor processed has an asset id, so this shouldn't throw (This instead of get to prevent yellow lines)

            Equipment equipment = context.allAssets().equipment(HydraulicKey.of(armorTextureLocation));
            if (equipment == null) {
                continue;
            }
            List<EquipmentLayer> layers = equipment.layers().get(layerType);
            if (layers == null || layers.isEmpty()) {
                continue; // We have no layers that we can convert, so we can just skip this one
            }
            String texture = createTexture(context, armorItemLocation, layerType.name().toLowerCase(Locale.ROOT), layers);
            if (texture == null) {
                context.logger().warn("Could not find any texture for the armor {}", armorItemLocation);
                continue;
            }

            Attachables armorAttachable = new Attachables();
            armorAttachable.formatVersion("1.10.0");

            Description description = new Description();
            description.identifier(armorItemLocation.toString());
            description.materials(ATTACHABLE_MATERIALS);
            description.scripts(ATTACHABLE_SCRIPTS);
            description.renderControllers(new String[] { "controller.render.armor" });

            // Change the query to match the item
            // This should always work as armour should have 2d item models
            // If its 3d this will break as the item won't have the `item.` prefix
            // TODO Register another attachable for 3d items? Or just work out which is correct from here
            Map<String, String> items = new HashMap<>() {{
                put(armorItemLocation + "_item", "query.owner_identifier == 'minecraft:player'");
            }};
            description.item(items);

            description.textures(ImmutableMap.of("default", texture, "enchanted", "textures/misc/enchanted_actor_glint"));

            String geometryType = "";
            switch (layerType) {
                case EquipmentLayerType.HUMANOID -> {
                    switch (equippable.slot()) {
                        case EquipmentSlot.HEAD -> geometryType = "geometry.player.armor.helmet";
                        case EquipmentSlot.CHEST -> geometryType = "geometry.player.armor.chestplate";
                        case EquipmentSlot.FEET -> geometryType = "geometry.player.armor.boots";
                    }
                }
                case EquipmentLayerType.HUMANOID_LEGGINGS -> geometryType = "geometry.player.armor.leggings";
                case EquipmentLayerType.HORSE_BODY -> {} // TODO: Handle adding horse armor, might need to PR geyser for the slot
            }

            description.geometry(Map.of("default", geometryType));

            Attachable attachable = new Attachable();
            attachable.description(description);
            armorAttachable.attachable(attachable);

            context.bedrockResourcePack().addAttachable(armorAttachable, "attachables/" + armorItemLocation.getNamespace() + "/" + armorItemLocation.getPath() + ".json");
        }
    }

    /**
     * Gets the texture for a set of equipment layers. Attachables can only show a single
     * texture without a tint, so the layers are combined if there is more to them.
     *
     * @param context the post-process context
     * @param item the item the layers are for
     * @param layerType the folder that has the textures for the type of layer
     * @param layers the layers, bottom first
     * @return the path of the texture on Bedrock, or null if no texture exists
     */
    @Nullable
    private static String createTexture(@NotNull PackPostProcessContext<ArmorPackModule> context, @NotNull Identifier item,
                                        @NotNull String layerType, @NotNull List<EquipmentLayer> layers) {
        ModAssets assets = context.allAssets();
        List<Key> textures = new ArrayList<>();
        List<BufferedImage> images = new ArrayList<>();
        List<Integer> tints = new ArrayList<>();
        for (EquipmentLayer layer : layers) {
            if (layer.dye() != null && layer.dye().colorWhenUndyed() == null) {
                continue; // Only shown when it's dyed
            }

            Key key = Key.key(layer.texture().namespace(), ARMOR_TEXTURE_LOCATION.formatted(layerType, layer.texture().value()));
            Texture texture = assets.texture(key);
            BufferedImage image = texture == null ? null : ImageUtil.read(texture.data());
            if (image != null) {
                textures.add(key);
                images.add(image);
                tints.add(layer.dye() == null ? ImageUtil.UNTINTED : layer.dye().colorWhenUndyed() & 0xFFFFFF);
            }
        }

        if (textures.isEmpty()) {
            return null;
        } else if (textures.size() == 1 && tints.getFirst() == ImageUtil.UNTINTED) {
            return assets.bedrockPath(textures.getFirst());
        }

        String path = "textures/entity/" + context.mod().namespace() + "/baked/" + layerType + "/" + item.getPath();
        context.bedrockResourcePack().addExtraFile(ImageUtil.toPng(ImageUtil.combine(images, tints)), path + ".png");
        return path;
    }

    @Override
    public boolean test(@NotNull PackPostProcessContext<ArmorPackModule> context) {
        return context.registryValues(BuiltInRegistries.ITEM).stream().anyMatch(item -> item.components().has(DataComponents.EQUIPPABLE) && item.components().get(DataComponents.EQUIPPABLE).assetId().isPresent());
    }

    private static @Nullable EquipmentLayerType getEquipmentLayer(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD, CHEST, FEET -> EquipmentLayerType.HUMANOID;
            case LEGS -> EquipmentLayerType.HUMANOID_LEGGINGS;
            default -> null;
        };
    }
}
