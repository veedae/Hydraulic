package org.geysermc.hydraulic.item;

import com.google.auto.service.AutoService;
import net.kyori.adventure.key.Key;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.JukeboxPlayable;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineCustomItemsEvent;
import org.geysermc.geyser.api.item.custom.v2.CustomItemBedrockOptions;
import org.geysermc.geyser.api.item.custom.v2.NonVanillaCustomItemDefinition;
import org.geysermc.geyser.api.item.custom.v2.component.geyser.GeyserBlockPlacer;
import org.geysermc.geyser.api.item.custom.v2.component.geyser.GeyserChargeable;
import org.geysermc.geyser.api.item.custom.v2.component.geyser.GeyserItemDataComponents;
import org.geysermc.geyser.api.util.Unit;
import org.geysermc.hydraulic.block.BlockModel;
import org.geysermc.hydraulic.component.ComponentConverter;
import org.geysermc.hydraulic.pack.ModAssets;
import org.geysermc.hydraulic.pack.PackLogListener;
import org.geysermc.hydraulic.pack.PackModule;
import org.geysermc.hydraulic.pack.context.PackEventContext;
import org.geysermc.hydraulic.pack.context.PackPostProcessContext;
import org.geysermc.hydraulic.pack.context.PackPreProcessContext;
import org.geysermc.hydraulic.util.HydraulicKey;
import org.geysermc.hydraulic.util.PackUtil;
import org.geysermc.pack.bedrock.resource.BedrockResourcePack;
import org.jetbrains.annotations.NotNull;
import team.unnamed.creative.item.ReferenceItemModel;
import team.unnamed.creative.model.Model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@AutoService(PackModule.class)
public class ItemPackModule extends PackModule<ItemPackModule> {
    private final Map<Item, ItemIcon> icons = new HashMap<>();
    private final Set<Item> handheldItems = new HashSet<>();

    public ItemPackModule() {
        this.listenOn(GeyserDefineCustomItemsEvent.class, this::onDefineCustomItems);

        this.preProcess(this::preProcess);
        this.postProcess(this::postProcess);
    }

    private void preProcess(@NotNull PackPreProcessContext<ItemPackModule> context) {
        ModAssets assets = context.allAssets();
        PackLogListener logListener = new PackLogListener(context.logger());
        for (Item item : context.registryValues(BuiltInRegistries.ITEM)) {
            Identifier itemLocation = BuiltInRegistries.ITEM.getKey(item);

            List<ItemIcon.Layer> layers = new ArrayList<>();
            boolean flat = true;
            for (ReferenceItemModel reference : ItemModels.inInventory(assets, item)) {
                Model model = assets.model(reference.model());
                if (model == null) {
                    context.logger().warn("Missing model {} for item {}", reference.model(), itemLocation);
                    continue;
                }

                BlockModel resolved = BlockModel.of(assets, model, logListener);
                if (resolved.elements().isEmpty()) {
                    layers.addAll(ItemIcon.layers(assets, resolved, reference.tints()));
                } else {
                    flat = false;
                }

                if (PackUtil.modelParents(assets, model).contains(Model.ITEM_HANDHELD)) {
                    this.handheldItems.add(item);
                }
            }

            // Everything else is shown as a block, see BlockPackModule
            if (flat && !layers.isEmpty()) {
                this.icons.put(item, new ItemIcon(layers));
            } else if (flat && !(item instanceof BlockItem)) {
                context.logger().warn("Item {} has no textures, skipping its icon", itemLocation);
            }
        }
    }

    private void postProcess(@NotNull PackPostProcessContext<ItemPackModule> context) {
        ModAssets assets = context.allAssets();
        BedrockResourcePack bedrockPack = context.bedrockResourcePack();

        List<Item> items = context.registryValues(BuiltInRegistries.ITEM);
        context.logger().info("Items to convert: {} in mod {}", items.size(), context.mod().id());

        for (Item item : items) {
            ItemIcon icon = this.icons.get(item);
            if (icon == null) {
                continue;
            }

            Identifier itemLocation = BuiltInRegistries.ITEM.getKey(item);
            Key texture = icon.texture(assets);
            if (texture != null && context.mod().equals(assets.textureOwner(texture))) {
                bedrockPack.addItemTexture(itemLocation.toString(), assets.bedrockPath(texture));
                continue;
            }

            byte[] image = icon.bake(assets);
            if (image == null) {
                context.logger().warn("Could not find any texture for the icon of {}", itemLocation);
                continue;
            }

            String path = "textures/items/" + context.mod().namespace() + "/baked/" + itemLocation.getPath();
            bedrockPack.addExtraFile(image, path + ".png");
            bedrockPack.addItemTexture(itemLocation.toString(), path);
        }
    }

    @Override
    public boolean test(@NotNull PackPostProcessContext<ItemPackModule> context) {
        return !context.registryValues(BuiltInRegistries.ITEM).isEmpty();
    }

    private void onDefineCustomItems(PackEventContext<GeyserDefineCustomItemsEvent, ItemPackModule> context) {
        GeyserDefineCustomItemsEvent event = context.event();
        List<Item> items = context.registryValues(BuiltInRegistries.ITEM);

        DefaultedRegistry<Item> registry = BuiltInRegistries.ITEM;
        for (Item item : items) {
            Identifier itemLocation = registry.getKey(item);

            try {
                NonVanillaCustomItemDefinition.Builder customItemDefinition = NonVanillaCustomItemDefinition.builder(
                        org.geysermc.geyser.api.util.Identifier.of(itemLocation.toString()),
                        org.geysermc.geyser.api.util.Identifier.of(itemLocation.toString()),
                        registry.getId(item)
                )
                        .displayName("%" + item.getDescriptionId());

                CustomItemBedrockOptions.Builder customItemOptions = CustomItemBedrockOptions.builder()
                        .allowOffhand(true);

                // Add the icon if it should have an icon. This won't change in the hotbar when it's used
                boolean hasIcon = this.icons.containsKey(item);
                if (hasIcon) {
                    customItemOptions.icon(itemLocation.toString());
                }

                // Make it handheld if need be
                if (hasIcon && this.handheldItems.contains(item)) {
                    customItemOptions.displayHandheld(true);
                }

                // Set the creative mappings
                CreativeMappings.setup(item, customItemOptions);

                // Set all bedrock components using what java components we have
                ComponentConverter.setGeyserComponents(
                        item.components(),
                        customItemDefinition,
                        customItemOptions
                );

                // Set the needed component for bows to work correctly
                if (item instanceof BowItem) {
                    customItemDefinition.component(
                            GeyserItemDataComponents.CHARGEABLE,
                            GeyserChargeable.builder()
                                    .maxDrawDuration(1f)
                                    .chargeOnDraw(false)
                    );
                }

                // Set the needed component for crossbows to work correctly
                if (item instanceof CrossbowItem) {
                    customItemDefinition.component(
                            GeyserItemDataComponents.CHARGEABLE,
                            GeyserChargeable.builder()
                                    .maxDrawDuration(0f)
                                    .chargeOnDraw(true)
                    );
                }

                // Items that look different to the block they place, or that don't place any, have their own one
                Identifier shownBlock = context.storage().itemBlocks().get(item);
                if (item instanceof BlockItem blockItem) {
                    if (shownBlock == null) {
                        shownBlock = BuiltInRegistries.BLOCK.getKey(blockItem.getBlock());
                    }

                    CreativeMappings.setupBlock(blockItem.getBlock(), customItemOptions);
                }

                // Set the block_placer component to the correct block
                // This fixes animations sometimes not showing
                if (shownBlock != null) {
                    customItemDefinition.component(
                            GeyserItemDataComponents.BLOCK_PLACER,
                            GeyserBlockPlacer.of(HydraulicKey.of(shownBlock), !hasIcon)
                    );
                }

                // Spawn eggs can spawn multiple if this isnt set
                if (item instanceof SpawnEggItem) {
                    customItemDefinition.component(GeyserItemDataComponents.ENTITY_PLACER, Unit.INSTANCE);
                }

                // Put the song name onto a second line of the name like Bedrock does
                JukeboxPlayable playable = item.components().get(DataComponents.JUKEBOX_PLAYABLE);
                if (playable != null && playable.song().isBound()) {
                    customItemDefinition.displayName(item.components().getOrDefault(DataComponents.RARITY, Rarity.COMMON).color()
                            + Language.getInstance().getOrDefault(item.getDescriptionId())
                            + "\n§7" + playable.song().value().description().getString() + "§f");
                }

                customItemDefinition.bedrockOptions(customItemOptions);

                event.register(customItemDefinition.build());
            } catch (Exception e) {
                context.logger().error("Unable to register {}:", itemLocation, e);
            }
        }
    }
}
