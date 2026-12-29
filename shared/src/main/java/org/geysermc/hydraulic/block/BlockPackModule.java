package org.geysermc.hydraulic.block;

import com.google.auto.service.AutoService;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.Fluids;
import org.geysermc.geyser.api.block.custom.CustomBlockData;
import org.geysermc.geyser.api.block.custom.CustomBlockState;
import org.geysermc.geyser.api.block.custom.NonVanillaCustomBlockData;
import org.geysermc.geyser.api.block.custom.component.CustomBlockComponents;
import org.geysermc.geyser.api.block.custom.component.GeometryComponent;
import org.geysermc.geyser.api.block.custom.component.MaterialInstance;
import org.geysermc.geyser.api.block.custom.component.PlacementConditions;
import org.geysermc.geyser.api.block.custom.component.PlacementConditions.BlockFilterType;
import org.geysermc.geyser.api.block.custom.component.PlacementConditions.Face;
import org.geysermc.geyser.api.block.custom.component.TransformationComponent;
import org.geysermc.geyser.api.block.custom.nonvanilla.JavaBlockState;
import org.geysermc.geyser.api.block.custom.nonvanilla.JavaBoundingBox;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineCustomBlocksEvent;
import org.geysermc.geyser.level.physics.PistonBehavior;
import org.geysermc.hydraulic.item.CreativeMappings;
import org.geysermc.hydraulic.item.ItemModels;
import org.geysermc.hydraulic.pack.PackModule;
import org.geysermc.hydraulic.pack.context.PackEventContext;
import org.geysermc.hydraulic.pack.context.PackPostProcessContext;
import org.geysermc.hydraulic.pack.context.PackPreProcessContext;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.geysermc.hydraulic.renderer.BlockRenderers;
import org.geysermc.hydraulic.util.ImageUtil;
import org.geysermc.pack.bedrock.resource.BedrockResourcePack;
import org.geysermc.pack.bedrock.resource.Blocks;
import org.geysermc.pack.bedrock.resource.Sounds;
import org.geysermc.pack.converter.pipeline.AssetConverters;
import org.geysermc.pack.converter.pipeline.ConverterPipeline;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.ResourcePack;
import team.unnamed.creative.item.ReferenceItemModel;

import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@AutoService(PackModule.class)
public class BlockPackModule extends PackModule<BlockPackModule> {
    // TODO: Use destructible_by_mining false for unbreakable blocks once Geyser's API supports it
    private static final float UNBREAKABLE_DESTROY_TIME = 1_000_000f;
    private static final int MAX_LIGHT = 15;
    private static final TransformationComponent NOT_ROTATED = new TransformationComponent(0, 0, 0);

    // Mod id -> converter
    private final Map<String, BlockModelConverter> converters = new HashMap<>();
    private final Map<Block, BlockVisuals> visuals = new HashMap<>();
    // Only has the items that are shown in 3D and don't look like the block they place
    private final Map<Item, BlockVisual> itemVisuals = new HashMap<>();
    private BlockRenderers renderers;

    public BlockPackModule() {
        this.listenOn(GeyserDefineCustomBlocksEvent.class, this::onDefineCustomBlocks);

        this.preProcess(this::preProcess);
        this.postProcess(this::postProcess);
    }

    private void preProcess(@NotNull PackPreProcessContext<BlockPackModule> context) {
        Map<String, StateDefinition> definitions = new HashMap<>();
        for (var blockState : context.assets(ResourcePack::blockStates)) {
            definitions.put(blockState.key().toString(), new StateDefinition(blockState));
        }

        BlockModelConverter converter = new BlockModelConverter(context, this.renderers(context));
        this.converters.put(context.mod().id(), converter);
        for (Block block : context.registryValues(BuiltInRegistries.BLOCK)) {
            StateDefinition definition = definitions.get(BuiltInRegistries.BLOCK.getKey(block).toString());
            if (!this.convertBlock(context, converter, block, definition) && definition != null) {
                this.convertBlock(context, converter, block, null);
            }
        }

        for (Item item : context.registryValues(BuiltInRegistries.ITEM)) {
            try {
                convertItem(context, converter, item);
            } catch (Exception | LinkageError e) {
                context.logger().error("Failed to convert the models of item {}", BuiltInRegistries.ITEM.getKey(item), e);
            }
        }
    }

    private boolean convertBlock(@NotNull PackPreProcessContext<BlockPackModule> context, @NotNull BlockModelConverter converter,
                                 @NotNull Block block, @Nullable StateDefinition definition) {
        try {
            this.visuals.put(block, converter.convert(block, definition));
            return true;
        } catch (Exception | LinkageError e) {
            context.logger().error("Failed to convert the models of block {}", BuiltInRegistries.BLOCK.getKey(block), e);
            return false;
        }
    }

    /**
     * Gets what draws the blocks of a mod that aren't only shown with models.
     */
    @Nullable
    private BlockRenderers renderers(@NotNull PackPreProcessContext<BlockPackModule> context) {
        if (context.mod().origin().isEmpty() || context.registryValues(BuiltInRegistries.BLOCK).stream().noneMatch(block -> block instanceof EntityBlock || block instanceof LiquidBlock)) {
            return null;
        }

        try {
            if (this.renderers == null) {
                this.renderers = new BlockRenderers(context.hydraulic());
            }
            this.renderers.add(context.mod(), context.logger());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            context.logger().error("Could not find out what draws the blocks of {}", context.mod().id(), e);
        }
        return this.renderers;
    }

    private void convertItem(@NotNull PackPreProcessContext<BlockPackModule> context, @NotNull BlockModelConverter converter, @NotNull Item item) {
        List<ReferenceItemModel> models = ItemModels.inInventory(context.allAssets(), item);
        if (!converter.hasElements(models)) {
            return; // It has an icon, or uses its block if there are no models at all
        }

        BlockVisual visual = converter.convertItem(item, models);
        BlockVisuals placed = this.visuals.get(Block.byItem(item));
        if (placed == null || !visual.equals(placed.states().defaultValue())) {
            this.itemVisuals.put(item, visual);
            context.storage().itemBlocks().put(item, BlockIdentifiers.inInventory(item));
        }
    }

    @Override
    @NotNull
    public List<ConverterPipeline<?, ?>> converters(@NotNull ModInfo mod) {
        BlockModelConverter converter = this.converters.get(mod.id());
        if (converter == null) {
            return List.of();
        }

        return List.of(AssetConverters.create((pack, context) -> converter.geometries(), AssetConverters.MODEL, AssetConverters.MODEL));
    }

    private void postProcess(@NotNull PackPostProcessContext<BlockPackModule> context) {
        BedrockResourcePack bedrockPack = context.bedrockResourcePack();

        BlockSounds sounds = BlockSounds.of(context.registryValues(BuiltInRegistries.BLOCK));
        // Sorted, as the order would otherwise change on every start, along with the pack
        Map<String, Blocks> blocks = new TreeMap<>(sounds.blocks());
        context.storage().itemBlocks().forEach((item, identifier) -> {
            Blocks placed = sounds.blocks().get(BlockIdentifiers.of(Block.byItem(item)).toString());
            if (placed != null) {
                blocks.put(identifier.toString(), placed);
            }
        });
        blocks.forEach(bedrockPack::addBlock);

        Sounds blockSounds = sounds.sounds();
        if (blockSounds != null && bedrockPack.sounds() != null) {
            bedrockPack.sounds().blockSounds(blockSounds.blockSounds());
            bedrockPack.sounds().interactiveSounds(blockSounds.interactiveSounds());
        } else if (blockSounds != null) {
            bedrockPack.sounds(blockSounds);
        }

        BlockModelConverter converter = this.converters.get(context.mod().id());
        converter.atlas().addTo(bedrockPack);
        converter.cullingRules().forEach((identifier, rules) -> bedrockPack.addExtraFile(rules, CullingRules.path(identifier)));
    }

    @Override
    public boolean test(@NotNull PackPostProcessContext<BlockPackModule> context) {
        return !context.registryValues(BuiltInRegistries.BLOCK).isEmpty() || !context.storage().itemBlocks().isEmpty();
    }

    private void onDefineCustomBlocks(PackEventContext<GeyserDefineCustomBlocksEvent, BlockPackModule> context) {
        for (Block block : context.registryValues(BuiltInRegistries.BLOCK)) {
            try {
                registerBlock(context.event(), block);
            } catch (Exception | LinkageError e) {
                context.logger().error("Failed to register block {}", BuiltInRegistries.BLOCK.getKey(block), e);
            }
        }

        context.storage().itemBlocks().forEach((item, identifier) -> {
            try {
                registerItemBlock(context.event(), item, identifier);
            } catch (Exception | LinkageError e) {
                context.logger().error("Failed to register block {}", identifier, e);
            }
        });
    }

    private void registerBlock(@NotNull GeyserDefineCustomBlocksEvent event, @NotNull Block block) {
        BlockState defaultState = block.defaultBlockState();
        BlockComponents components = createComponents(block);
        components.base()
                .displayName("%" + block.getDescriptionId())
                .friction(Math.clamp(1 - block.getFriction(), 0, 0.9f))
                .destructibleByMining(block.defaultDestroyTime() < 0 ? UNBREAKABLE_DESTROY_TIME : block.defaultDestroyTime()); // TODO: Check

        Identifier identifier = BlockIdentifiers.of(block);
        CustomBlockData.Builder builder = NonVanillaCustomBlockData.builder()
                .name(identifier.getPath())
                .namespace(identifier.getNamespace())
                .includedInCreativeInventory(true)
                .components(components.base().build())
                .permutations(components.permutations());

        List<Property<?>> properties = defaultState.getProperties().stream().filter(components.properties()::contains).toList();
        properties.forEach(property -> BlockProperties.add(builder, property, defaultState));

        CreativeMappings.setupBlock(block, builder);

        CustomBlockData blockData = builder.build();
        event.register(blockData);
        registerStates(event, block, blockData, properties);
    }

    /**
     * Registers a block that is only used to show an item, as Bedrock can only show blocks in 3D everywhere.
     * The client also shows it for a moment when the item places a block, until the server says which one it is.
     */
    private void registerItemBlock(@NotNull GeyserDefineCustomBlocksEvent event, @NotNull Item item, @NotNull Identifier identifier) {
        Block block = Block.byItem(item);
        BlockState state = block.defaultBlockState();
        BlockVisual visual = this.itemVisuals.get(item);

        CustomBlockComponents.Builder components = CustomBlockComponents.builder()
                .geometry(createGeometry(visual.geometry()))
                .selectionBox(BlockShapes.selectionBox(state, 0, 0))
                .collisionBoxes(BlockShapes.collisionBoxes(state, 0, 0));
        addTextures(components, visual.textures(), renderMethod(block, List.of(visual)));
        if (!(item instanceof BlockItem)) {
            // Never matches, as the block doesn't exist anywhere. Otherwise, the client would try to place it
            LinkedHashMap<String, BlockFilterType> onlyOnItself = new LinkedHashMap<>(Map.of(identifier.toString(), BlockFilterType.BLOCK));
            components.placementFilter(List.of(new PlacementConditions(EnumSet.allOf(Face.class), onlyOnItself)));
        }

        event.register(NonVanillaCustomBlockData.builder()
                .name(identifier.getPath())
                .namespace(identifier.getNamespace())
                .includedInCreativeInventory(false)
                .components(components.build())
                .build());
    }

    /**
     * Creates the components of a block that can be different for each of its states.
     */
    private BlockComponents createComponents(@NotNull Block block) {
        BlockVisuals visuals = this.visuals.get(block);
        StateValues<BlockVisual> states = visuals.states();

        // Bedrock needs every material instance of a block to share one render method, so pick it across all states
        String renderMethod = renderMethod(block, states.values());

        BlockComponents components = new BlockComponents();
        components.addProperties(visuals.boneProperties());
        components.add(states.map(BlockVisual::geometry), (builder, geometry) -> builder.geometry(createGeometry(geometry)));
        components.add(states.map(BlockVisual::textures), (builder, textures) -> addTextures(builder, textures, renderMethod));

        // Bedrock rejects transforming the empty geometry (it has no bounds), so only add this to blocks that need it
        StateValues<TransformationComponent> transformations = states.map(visual ->
                new TransformationComponent((360 - visual.rotX()) % 360, (360 - visual.rotY()) % 360, 0));
        if (transformations.values().stream().anyMatch(transformation -> !transformation.equals(NOT_ROTATED))) {
            components.add(transformations, CustomBlockComponents.Builder::transformation);
        }

        components.add(StateValues.of(block, state -> BlockShapes.selectionBox(state, states.get(state).rotX(), states.get(state).rotY())),
                CustomBlockComponents.Builder::selectionBox);
        components.add(StateValues.of(block, state -> BlockShapes.collisionBoxes(state, states.get(state).rotX(), states.get(state).rotY())),
                CustomBlockComponents.Builder::collisionBoxes);
        components.add(StateValues.of(block, state -> Math.clamp(state.getLightEmission(), 0, MAX_LIGHT)), CustomBlockComponents.Builder::lightEmission);
        // Water is a separate block on Bedrock which dims light by itself, so only count what the block does
        components.add(StateValues.of(block, state -> Math.clamp(state.trySetValue(BlockStateProperties.WATERLOGGED, false).getLightDampening(), 0, MAX_LIGHT)),
                CustomBlockComponents.Builder::lightDampening);
        return components;
    }

    /**
     * Registers what each Java state of a block is on Bedrock.
     *
     * @param event the event
     * @param block the block
     * @param blockData the Bedrock block
     * @param properties the properties the Bedrock block has
     */
    private static void registerStates(@NotNull GeyserDefineCustomBlocksEvent event, @NotNull Block block,
                                       @NotNull CustomBlockData blockData, @NotNull List<Property<?>> properties) {
        int blockId = BuiltInRegistries.BLOCK.getId(block);

        // States that are the same on Bedrock share theirs
        Map<BlockState, CustomBlockState> bedrockStates = new HashMap<>();
        Map<List<JavaBoundingBox>, JavaBoundingBox[]> collisions = new HashMap<>();
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            CustomBlockState bedrockState = bedrockStates.computeIfAbsent(StateValues.reduce(state, properties), reduced -> {
                CustomBlockState.Builder builder = blockData.blockStateBuilder();
                properties.forEach(property -> BlockProperties.set(builder, property, reduced));
                return builder.build();
            });

            PistonBehavior pistonBehavior = switch (state.getPistonPushReaction()) {
                case PUSH_PULL -> PistonBehavior.PUSH_PULL;
                case PUSH -> PistonBehavior.PUSH;
                case POPPED -> PistonBehavior.POPPED;
                case IMMOVEABLE -> PistonBehavior.IMMOVEABLE;
                case IGNORE_ENTITY -> PistonBehavior.IGNORE_ENTITY;
            };

            event.registerOverride(JavaBlockState.builder()
                    .identifier(BlockStateParser.serialize(state))
                    .javaId(Block.getId(state))
                    .blockHardness(block.defaultDestroyTime()) // TODO: Check
                    .canBreakWithHand(!state.requiresCorrectToolForDrops())
                    .waterlogged(!(block instanceof LiquidBlock) && state.getFluidState().is(Fluids.WATER))
                    .stateGroupId(blockId)
                    .pistonBehavior(pistonBehavior.name())
                    .collision(collisions.computeIfAbsent(BlockShapes.javaBoxes(state), boxes -> boxes.toArray(JavaBoundingBox[]::new)))
                    .build(), bedrockState);
        }
    }

    /**
     * Gets the Bedrock render method for a block from the most transparent texture across all of its states.
     * <p>
     * Bedrock requires every material instance of a block to use the same render method,
     * including across permutations, so this is worked out once per block.
     * @see <a href="https://wiki.bedrock.dev/blocks/block-visuals-intro#render-methods">Render methods</a>
     *
     * @param block the block
     * @param visuals how each state of the block looks
     * @return the render method
     */
    private static String renderMethod(@NotNull Block block, @NotNull Collection<BlockVisual> visuals) {
        ImageUtil.Transparency transparency = visuals.stream()
                .map(BlockVisual::transparency)
                .max(Comparator.naturalOrder())
                .orElse(ImageUtil.Transparency.OPAQUE);
        if (transparency == ImageUtil.Transparency.TRANSLUCENT) {
            return "blend";
        }

        if (block instanceof LeavesBlock) {
            return "alpha_test_to_opaque";
        }

        if (transparency == ImageUtil.Transparency.CUTOUT) {
            // Distance-based methods draw every state opaque far away, so only use them if every state occludes
            boolean occludes = block.getStateDefinition().getPossibleStates().stream().allMatch(BlockState::canOcclude);
            return occludes ? "alpha_test_single_sided_to_opaque" : "alpha_test_single_sided"; // E.g. overlays, or plants and doors
        }

        return "opaque";
    }

    private static GeometryComponent createGeometry(@NotNull BlockGeometry geometry) {
        return GeometryComponent.builder()
                .identifier(geometry.identifier())
                .culling(geometry.culling())
                .boneVisibility(geometry.boneVisibility())
                .build();
    }

    private static void addTextures(@NotNull CustomBlockComponents.Builder components, @NotNull Map<String, BlockTexture> textures, @NotNull String renderMethod) {
        textures.forEach((slot, texture) -> components.materialInstance(slot, createMaterialInstance(texture, renderMethod)));
    }

    private static MaterialInstance createMaterialInstance(@NotNull BlockTexture texture, @NotNull String renderMethod) {
        return MaterialInstance.builder()
                .texture(texture.id())
                .renderMethod(renderMethod)
                .faceDimming(texture.shaded())
                .ambientOcclusionExponent(texture.ambientOcclusion() ? 1.0f : 0.0f)
                .tintMethod(texture.tintMethod())
                // Without this the client always uses the first texture of a variations entry
                .textureVariation(texture.variation())
                .build();
    }
}
