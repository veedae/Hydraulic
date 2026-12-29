package org.geysermc.hydraulic.item;

import com.google.auto.service.AutoService;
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
import org.geysermc.hydraulic.block.BlockIdentifiers;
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
import team.unnamed.creative.model.Model;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
            try {
                this.findIcon(context, assets, item, logListener);
            } catch (Exception | LinkageError e) {
                context.logger().error("Failed to read the models of item {}", BuiltInRegistries.ITEM.getKey(item), e);
            }
        }
    }

    private void findIcon(@NotNull PackPreProcessContext<ItemPackModule> context, @NotNull ModAssets assets, @NotNull Item item, @NotNull PackLogListener logListener) {
        List<Model> models = ItemModels.inInventory(assets, item).stream()
                .map(reference -> assets.model(reference.model()))
                .filter(Objects::nonNull)
                .toList();
        if (models.stream().anyMatch(model -> PackUtil.modelParents(assets, model).contains(Model.ITEM_HANDHELD))) {
            this.handheldItems.add(item);
        }

        // Everything else is shown as a block, see BlockPackModule
        ItemIcon icon = ItemIcon.of(assets, item, logListener);
        if (icon != null) {
            this.icons.put(item, icon);
        } else if (models.isEmpty() && !(item instanceof BlockItem)) {
            context.logger().warn("Item {} has no models, skipping its icon", BuiltInRegistries.ITEM.getKey(item));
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
            try {
                String path = icon.addTo(bedrockPack, assets, context.mod(), itemLocation);
                if (path == null) {
                    context.logger().warn("Could not find any texture for the icon of {}", itemLocation);
                    continue;
                }

                bedrockPack.addItemTexture(itemLocation.toString(), path);
            } catch (RuntimeException e) {
                context.logger().error("Failed to add the icon of {}", itemLocation, e);
            }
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
                        shownBlock = BlockIdentifiers.of(blockItem.getBlock());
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
            } catch (Exception | LinkageError e) {
                context.logger().error("Unable to register {}:", itemLocation, e);
            }
        }
    }
}
