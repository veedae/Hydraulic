package org.geysermc.hydraulic.block;

import com.google.common.collect.ImmutableMap;
import com.google.gson.JsonObject;
import net.kyori.adventure.key.Key;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import org.geysermc.hydraulic.item.ItemModels;
import org.geysermc.hydraulic.pack.PackLogListener;
import org.geysermc.hydraulic.pack.context.PackPreProcessContext;
import org.geysermc.hydraulic.renderer.BlockRenderers;
import org.geysermc.hydraulic.renderer.DrawnCube;
import org.geysermc.hydraulic.renderer.FluidTextures;
import org.geysermc.hydraulic.util.GeoUtil;
import org.geysermc.hydraulic.util.HydraulicKey;
import org.geysermc.hydraulic.util.ImageUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.blockstate.MultiVariant;
import team.unnamed.creative.blockstate.Variant;
import team.unnamed.creative.item.ReferenceItemModel;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.ItemTransform;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.model.ModelTexture;
import team.unnamed.creative.texture.Texture;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Works out how to show the blocks and block items of a mod on Bedrock from their blockstates and models,
 * and collects what the mod's pack needs for that.
 */
public final class BlockModelConverter {
    // The material instance used for particles, and for every face without its own material instance
    private static final String DEFAULT_MATERIAL = "*";
    private static final Key BLOCK_MODEL = Key.key("block/block");
    private static final Vector3Float CUBE_SIZE = new Vector3Float(16, 16, 16);

    private final PackPreProcessContext<?> context;
    private final BlockRenderers renderers;
    private final TerrainAtlas atlas;
    // How blocks are shown as items unless their model changes it
    private final Map<ItemTransform.Type, ItemTransform> defaultDisplay;

    private final Map<Key, BlockModel> models = new HashMap<>();
    private final Map<Key, ImageUtil.Transparency> transparencies = new HashMap<>();
    private final Map<Key, Boolean> grayscale = new HashMap<>();
    // Geometry name -> model
    private final Map<String, Model> geometries = new LinkedHashMap<>();
    // Culling rule identifier -> culling rules
    private final Map<String, JsonObject> cullingRules = new HashMap<>();

    /**
     * @param context the context of the mod
     * @param renderers what draws the blocks that aren't only shown with models, or null if that isn't possible
     */
    public BlockModelConverter(@NotNull PackPreProcessContext<?> context, @Nullable BlockRenderers renderers) {
        this.context = context;
        this.renderers = renderers;
        this.atlas = new TerrainAtlas(context.allAssets());
        this.defaultDisplay = model(BLOCK_MODEL).display();
    }

    /**
     * Gets the models to create the geometries from that the converted blocks use.
     *
     * @return the models
     */
    @NotNull
    public Collection<Model> geometries() {
        return Collections.unmodifiableCollection(this.geometries.values());
    }

    /**
     * Gets the culling rules the converted blocks use.
     *
     * @return the culling rules, by their identifier
     */
    @NotNull
    public Map<String, JsonObject> cullingRules() {
        return Collections.unmodifiableMap(this.cullingRules);
    }

    /**
     * Gets the textures the converted blocks use.
     *
     * @return the terrain atlas
     */
    @NotNull
    public TerrainAtlas atlas() {
        return this.atlas;
    }

    /**
     * Works out how to show every state of a block.
     *
     * @param block the block
     * @param definition the blockstate file of the block, or null if it has none
     * @return the visuals
     */
    @NotNull
    public BlockVisuals convert(@NotNull Block block, @Nullable StateDefinition definition) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(block);

        BlockTints tints = tints(block);
        if (block instanceof LiquidBlock) {
            return new BlockVisuals(StateValues.of(block, state ->
                    fluid(state, definition == null ? List.of() : parts(id, definition.variants(state), tints))
            ), Set.of());
        }

        Map<List<MultiVariant>, List<Part>> variantParts = new HashMap<>();
        DrawnModels drawn = new DrawnModels(HydraulicKey.of(id), this.defaultDisplay);
        StateValues<List<Part>> stateParts = StateValues.of(block, state -> {
            boolean invisible = state.getRenderShape() == RenderShape.INVISIBLE;
            List<Part> models = List.of();
            if (!invisible || state.hasBlockEntity()) {
                models = definition == null ? List.of(Part.MISSING) : variantParts.computeIfAbsent(definition.variants(state), variants -> parts(id, variants, tints));
            }

            List<Part> shown = withDrawn(drawn, state, invisible ? List.of() : models);
            // Mods only add models to an invisible block if its renderer uses them, e.g. to move them
            List<Part> parts = shown.isEmpty() ? models : shown;
            boolean undrawn = !invisible && state.hasBlockEntity() && parts.stream().allMatch(part -> part.model().elements().isEmpty());
            if (!undrawn) {
                return parts;
            }

            Part door = state.getBlock() instanceof DoorBlock && !parts.isEmpty() ? door(state, parts.getFirst()) : null;
            return door == null ? withItemModel(state, parts, definition) : List.of(door);
        });
        if (stateParts.values().stream().anyMatch(parts -> parts.size() > 1)) {
            return combineParts(id, block, stateParts);
        }

        Map<List<Part>, BlockVisual> visuals = new HashMap<>();
        return new BlockVisuals(StateValues.of(block, state ->
                withCulling(state, visuals.computeIfAbsent(stateParts.get(state), parts -> single(block, parts.isEmpty() ? null : parts.getFirst())))
        ), Set.of());
    }

    /**
     * Checks if an item is shown in 3D, instead of as a flat icon.
     *
     * @param models the models of the item
     * @return whether any model has elements
     */
    public boolean hasElements(@NotNull List<ReferenceItemModel> models) {
        return models.stream().anyMatch(model -> !model(model.model()).elements().isEmpty());
    }

    /**
     * Works out how to show an item as a block. For the item of a block this is the same as the
     * default state of the block most of the time, but e.g. fences have a separate model for the item.
     *
     * @param item the item
     * @param models the models of the item
     * @return the visual
     */
    @NotNull
    public BlockVisual convertItem(@NotNull Item item, @NotNull List<ReferenceItemModel> models) {
        List<Part> parts = models.stream()
                .map(model -> new Part(model(model.model()), ModelRotation.NONE, List.of(), new BlockTints(tints(model), BlockTint.NONE, false)))
                .filter(part -> !part.model().elements().isEmpty())
                .toList();
        if (parts.size() == 1) {
            Block block = Block.byItem(item);
            return withCulling(block.defaultBlockState(), single(block, parts.getFirst()));
        }

        Slots slots = new Slots();
        List<Element> elements = new ArrayList<>();
        ImageUtil.Transparency transparency = ImageUtil.Transparency.OPAQUE;
        for (Part part : parts) {
            part.model().elements().forEach(element -> elements.add(withSlots(slots, part, Map.of(), element)));
            transparency = max(transparency, transparency(part.model()));
        }

        Part first = parts.getFirst();
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        slots.textures().put(DEFAULT_MATERIAL, particle(first, slots.textures().values()));
        String geometry = addGeometry(Key.key(id.getNamespace(), "inventory/" + id.getPath()), elements, first.model().display());
        return new BlockVisual(new BlockGeometry(geometry, null), 0, 0, slots.textures(), transparency);
    }

    /**
     * Java registers how blocks are tinted in client code, so use the tints
     * of the item instead. Those are nearly always the same, and in its definition.
     */
    private BlockTints tints(Block block) {
        for (ReferenceItemModel itemModel : ItemModels.inInventory(this.context.allAssets(), item(block))) {
            List<BlockTint> tints = tints(itemModel);
            boolean tintable = model(itemModel.model()).elements().stream()
                    .flatMap(element -> element.faces().values().stream())
                    .anyMatch(face -> face.tintIndex() != ElementFace.DEFAULT_TINT_INDEX);
            if (tintable) {
                return new BlockTints(tints, BlockTint.NONE, false);
            } else if (!tints.isEmpty()) {
                return new BlockTints(List.of(), tints.getFirst(), false); // The layers of flat icons are different to the ones of the block
            }
        }

        return new BlockTints(List.of(), BlockTint.guess(block), true);
    }

    // Items that place their block in their own way aren't linked to it, but have the same name
    private static Item item(Block block) {
        Item item = block.asItem();
        return item == Items.AIR ? BuiltInRegistries.ITEM.getValue(BuiltInRegistries.BLOCK.getKey(block)) : item;
    }

    private List<BlockTint> tints(ReferenceItemModel model) {
        return model.tints().stream().map(tint -> BlockTint.of(this.context.allAssets(), tint)).toList();
    }

    /**
     * Makes a full cube hide the same faces as Java when the block is next to others.
     */
    private static BlockVisual withCulling(BlockState state, BlockVisual visual) {
        return visual.geometry() == BlockGeometry.FULL_CUBE ? visual.withGeometry(cube(state)) : visual;
    }

    private static BlockGeometry cube(BlockState state) {
        if (state.getBlock() instanceof LeavesBlock) {
            return BlockGeometry.LEAVES_CUBE;
        }

        boolean hiddenAgainstItself = Arrays.stream(Direction.values()).allMatch(direction -> state.skipRendering(state, direction));
        return hiddenAgainstItself ? BlockGeometry.GLASS_CUBE : BlockGeometry.FULL_CUBE;
    }

    private List<Part> parts(Identifier block, List<MultiVariant> variants, BlockTints tints) {
        List<Part> parts = new ArrayList<>();
        for (MultiVariant multiVariant : variants) {
            if (multiVariant.variants().isEmpty()) {
                continue;
            }

            // Geometry and rotation come from the most common variant, see TextureVariations for the rest
            Variant variant = Collections.max(multiVariant.variants(), Comparator.comparingInt(Variant::weight));
            BlockModel model = model(variant.model());
            if (model == BlockModel.MISSING && variant instanceof ExtendedVariant extended && extended.hydraulic$isCustom()) {
                // The item is the best hint for what the mod draws, there's nothing to show without it
                model = itemModel(item(BuiltInRegistries.BLOCK.getValue(block)));
                if (model == null) {
                    continue;
                }
            } else if (model == BlockModel.MISSING) {
                this.context.logger().warn("Missing model {} for block {}", variant.model(), block);
            }

            parts.add(new Part(model, ModelRotation.of(variant), multiVariant.variants(), tints));
        }

        return parts;
    }

    /**
     * Adds what the renderer of the block draws to its models.
     */
    private List<Part> withDrawn(DrawnModels drawnModels, BlockState state, List<Part> models) {
        List<DrawnCube> cubes = this.renderers == null ? List.of() : this.renderers.draw(state, this.context.logger()).stream()
                .filter(cube -> this.context.allAssets().texture(HydraulicKey.of(cube.texture())) != null) // E.g. made by code
                .toList();
        if (cubes.isEmpty()) {
            return models;
        }

        // The model of a block that is only drawn has nothing but the texture of its particles
        ModelTexture particle = models.isEmpty() ? null : models.getFirst().model().texture(BlockModel.PARTICLE);
        DrawnModels.DrawnModel drawn = drawnModels.get(cubes, particle);
        List<Part> parts = new ArrayList<>(models);
        parts.removeIf(part -> part.model() == BlockModel.MISSING || part.model().elements().isEmpty());
        parts.add(new Part(drawn.model(), drawn.rotation(), List.of(), drawn.tints()));
        return parts;
    }

    /**
     * Shows a door that moves in its own way, like the ones of Create, as one that opens like others. Those have models
     * for that next to the one with their particles.
     */
    @Nullable
    private Part door(BlockState state, Part particles) {
        Key key = particles.model().key();
        if (!key.value().endsWith("/" + BlockModel.PARTICLE)) {
            return null;
        }

        String half = state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? "block_bottom" : "block_top";
        BlockModel model = model(Key.key(key.namespace(), key.value().substring(0, key.value().length() - BlockModel.PARTICLE.length()) + half));
        return model == BlockModel.MISSING ? null : new Part(model, ModelRotation.ofDoor(state), List.of(), particles.tints());
    }

    /**
     * Shows a block that is only drawn by code that can't be used like its item, in the direction of the block.
     */
    private List<Part> withItemModel(BlockState state, List<Part> parts, @Nullable StateDefinition definition) {
        BlockModel model = itemModel(item(state.getBlock()));
        if (model == null) {
            return parts;
        }

        // The code also turns the block if its file doesn't
        boolean turnedByFile = !parts.isEmpty() && definition != null && definition.hasRotations();
        ModelRotation rotation = turnedByFile ? parts.getFirst().rotation() : ModelRotation.of(state);
        return List.of(new Part(model, rotation, List.of(), tints(state.getBlock())));
    }

    @Nullable
    private BlockModel itemModel(Item item) {
        return ItemModels.inInventory(this.context.allAssets(), item).stream()
                .map(model -> model(model.model()))
                .filter(model -> !model.elements().isEmpty())
                .findFirst()
                .orElse(null);
    }

    private BlockModel model(Key key) {
        return this.models.computeIfAbsent(key, k -> {
            Model model = this.context.allAssets().model(k);
            return model == null ? BlockModel.MISSING : BlockModel.of(this.context.allAssets(), model, new PackLogListener(this.context.logger()));
        });
    }

    /**
     * Shows a single model, or nothing if there is none.
     */
    private BlockVisual single(Block block, @Nullable Part part) {
        if (part == null || part.model().elements().isEmpty()) {
            BlockTexture particle = particle(part == null ? Part.MISSING : part, List.of());
            return new BlockVisual(BlockGeometry.EMPTY, 0, 0, Map.of(DEFAULT_MATERIAL, particle), ImageUtil.Transparency.OPAQUE);
        }

        BlockModel model = part.model();
        boolean baked = part.rotation().needsBaking();
        List<Element> elements = baked ? part.rotatedElements() : model.elements();
        int rotX = baked ? 0 : part.rotation().x();
        int rotY = baked ? 0 : part.rotation().y();

        Map<String, String> variations = TextureVariations.collect(part.variants(), this::model, this.context.allAssets(), this.atlas);
        // The full block geometry from vanilla is always shown like most blocks are
        Map<CubeFace, ElementFace> cube = model.display().equals(this.defaultDisplay) ? fullCube(elements) : null;
        if (cube != null) {
            Map<String, BlockTexture> textures = new HashMap<>();
            cube.forEach((direction, face) -> textures.put(direction.name().toLowerCase(Locale.ROOT), texture(part, variations, elements.getFirst(), face)));

            // Faces without their own material use the default one
            BlockTexture particle = particle(part, textures.values());
            textures.values().removeIf(particle::equals);
            textures.put(DEFAULT_MATERIAL, particle);
            return new BlockVisual(BlockGeometry.FULL_CUBE, rotX, rotY, textures, transparency(model));
        }

        Slots slots = new Slots();
        List<Element> slotted = elements.stream().map(element -> withSlots(slots, part, variations, element)).toList();

        Key key = baked ? part.rotation().appendTo(model.shapeKey()) : model.shapeKey();
        slots.textures().put(DEFAULT_MATERIAL, particle(part, slots.textures().values()));
        BlockGeometry geometry = new BlockGeometry(addGeometry(key, slotted, model.display()), block instanceof LeavesBlock ? addLeavesCulling(key, slotted) : null);
        return new BlockVisual(geometry, rotX, rotY, slots.textures(), transparency(model));
    }

    /**
     * Shows multiple models at once, by combining every model the block can have into
     * a single geometry and only showing the bones of the ones that are in the current state.
     */
    private BlockVisuals combineParts(Identifier id, Block block, StateValues<List<Part>> stateParts) {
        Set<Part> parts = new LinkedHashSet<>();
        stateParts.values().forEach(parts::addAll);

        Slots slots = new Slots();
        List<Element> elements = new ArrayList<>();
        Map<String, String> boneVisibility = new LinkedHashMap<>();
        Set<Property<?>> boneProperties = new HashSet<>();
        ImageUtil.Transparency transparency = ImageUtil.Transparency.OPAQUE;
        for (Part part : parts) {
            StateValues<Boolean> visible = stateParts.map(visibleParts -> visibleParts.contains(part));
            String condition = visible.conditionFor(true);
            boneProperties.addAll(visible.properties());

            for (Element element : part.rotatedElements()) {
                if (condition != null) {
                    boneVisibility.put(GeoUtil.boneName(elements.size()), condition);
                }

                elements.add(withSlots(slots, part, Map.of(), element));
            }

            transparency = max(transparency, transparency(part.model()));
        }

        Part particlePart = Stream.concat(stateParts.defaultValue().stream(), parts.stream()).findFirst().orElseThrow();
        if (elements.isEmpty()) {
            BlockVisual empty = single(block, particlePart);
            return new BlockVisuals(StateValues.of(block, state -> empty), Set.of());
        }

        String geometry = addGeometry(Key.key(id.getNamespace(), "multipart/" + id.getPath()), elements, this.defaultDisplay);
        slots.textures().put(DEFAULT_MATERIAL, particle(particlePart, slots.textures().values()));
        BlockVisual visual = new BlockVisual(new BlockGeometry(geometry, null, boneVisibility), 0, 0, slots.textures(), transparency);
        return new BlockVisuals(StateValues.of(block, state -> visual), boneProperties);
    }

    /**
     * Fluids have no block model, so use the shared geometry for the fluid height.
     */
    private BlockVisual fluid(BlockState state, List<Part> parts) {
        FluidTextures textures = fluidTextures(state.getBlock(), parts);
        if (textures == null) {
            return single(state.getBlock(), Part.MISSING);
        }

        BlockTexture stillTexture = new BlockTexture(this.atlas.add(textures.still(), textures.tint()), null, true, true, false);
        BlockTexture flowTexture = new BlockTexture(this.atlas.add(textures.flowing(), textures.tint()), null, true, true, false);

        BlockGeometry geometry = new BlockGeometry(GeoUtil.fluidGeometry(state.getValue(LiquidBlock.LEVEL)), CullingRules.FLUID);
        return new BlockVisual(geometry, 0, 0, ImmutableMap.of(DEFAULT_MATERIAL, flowTexture, "up", stillTexture, "down", stillTexture), transparency(textures.still()));
    }

    /**
     * Gets the textures of a fluid. These are only set in the code of the client, but its model usually has
     * the still one for the particles.
     */
    @Nullable
    private FluidTextures fluidTextures(Block block, List<Part> parts) {
        FluidTextures registered = this.renderers == null ? null : this.renderers.fluid(block.defaultBlockState().getFluidState().getType());
        if (registered != null) {
            return registered;
        }

        ModelTexture particle = parts.isEmpty() ? null : parts.getFirst().model().texture(BlockModel.PARTICLE);
        Key still = particle == null ? null : particle.key();
        if (still == null) {
            return null;
        }

        Key flowing = Key.key(still.namespace(), still.value().replaceFirst("_still$", "_flow"));
        boolean missing = this.context.allAssets().texture(flowing) == null && this.context.allAssets().texture(still) != null;
        return new FluidTextures(still, missing ? still : flowing, ImageUtil.UNTINTED);
    }

    /**
     * Gets the faces of a model that is just a full cube, which can use the full block geometry from vanilla.
     *
     * @return the faces, or null if the model isn't a full cube
     */
    @Nullable
    private static Map<CubeFace, ElementFace> fullCube(List<Element> elements) {
        Element element = elements.getFirst();
        if (elements.size() != 1 || element.rotation() != null || !element.from().equals(Vector3Float.ZERO) || !element.to().equals(CUBE_SIZE)) {
            return null;
        }

        for (CubeFace direction : CubeFace.values()) {
            ElementFace face = element.faces().get(direction);
            if (face == null || face.rotation() != 0 || !face.uv().equals(DefaultUvs.defaultUv(direction, Vector3Float.ZERO, CUBE_SIZE))) {
                return null;
            }
        }

        return element.faces();
    }

    /**
     * Adds a geometry to the pack.
     *
     * @return the identifier of the geometry
     */
    private String addGeometry(Key key, List<Element> modelElements, Map<ItemTransform.Type, ItemTransform> display) {
        List<Element> elements = SizeLimit.fit(modelElements);
        String baseName = GeoUtil.geometryName(key);
        String name = baseName;
        // Models with the same shape can still need different slots, e.g. if only one of them is tinted
        for (int i = 2; !this.geometries.computeIfAbsent(name, k -> geometry(k, elements, display)).elements().equals(elements); i++) {
            name = baseName + "_" + i;
        }
        return "geometry." + name;
    }

    private static Model geometry(String name, List<Element> elements, Map<ItemTransform.Type, ItemTransform> display) {
        // PackConverter only uses the end of the path, so put the whole name there to keep models in different folders apart
        return Model.model().key(Key.key(name)).elements(elements).display(display).build();
    }

    private String addLeavesCulling(Key key, List<Element> elements) {
        String identifier = CullingRules.identifier(key);
        this.cullingRules.computeIfAbsent(identifier, id -> CullingRules.leaves(id, elements));
        return identifier;
    }

    private Element withSlots(Slots slots, Part part, Map<String, String> variations, Element element) {
        Map<CubeFace, ElementFace> faces = new EnumMap<>(CubeFace.class);
        // The names have to stay the same after a restart, so don't rely on the order of the element's map
        for (CubeFace direction : CubeFace.values()) {
            ElementFace face = element.faces().get(direction);
            if (face != null) {
                String slot = slots.slot(slotName(face), texture(part, variations, element, face));
                faces.put(direction, ElementFace.face(face.uv(), "#" + slot, face.cullFace(), face.rotation(), face.tintIndex()));
            }
        }

        return element.toBuilder().faces(faces).build();
    }

    private BlockTexture texture(Part part, Map<String, String> variations, Element element, ElementFace face) {
        String slot = slotName(face);
        Key key = textureKey(part.model(), slot);
        BlockTint tint = part.tints().get(face.tintIndex(), key != null && isGrayscale(key));

        String variation = tint.color() == ImageUtil.UNTINTED ? variations.get(slot) : null;
        return new BlockTexture(
                variation != null ? variation : textureId(key, tint),
                tint.method(),
                element.shade(),
                part.model().ambientOcclusion(),
                variation != null
        );
    }

    /**
     * Gets the texture that is used for particles.
     */
    private BlockTexture particle(Part part, Collection<BlockTexture> textures) {
        Key key = textureKey(part.model(), BlockModel.PARTICLE);
        BlockTint tint = part.tints().get(0, key != null && isGrayscale(key));
        String tintedId = textureId(key, tint);
        return textures.stream()
                .filter(texture -> texture.id().equals(tintedId)) // Particles are tinted like the block is
                .findFirst()
                .orElseGet(() -> new BlockTexture(textureId(key, BlockTint.NONE), null, true, part.model().ambientOcclusion(), false));
    }

    @Nullable
    private static Key textureKey(BlockModel model, String slot) {
        ModelTexture texture = model.texture(slot);
        return texture == null ? null : texture.key();
    }

    private String textureId(@Nullable Key texture, BlockTint tint) {
        return texture == null ? TerrainAtlas.MISSING : this.atlas.add(texture, tint.color());
    }

    private boolean isGrayscale(Key key) {
        return this.grayscale.computeIfAbsent(key, k -> {
            Texture texture = this.context.allAssets().texture(k);
            BufferedImage image = texture == null ? null : ImageUtil.read(texture.data());
            return image != null && ImageUtil.isGrayscale(image);
        });
    }

    private ImageUtil.Transparency transparency(BlockModel model) {
        ImageUtil.Transparency transparency = ImageUtil.Transparency.OPAQUE;
        for (Element element : model.elements()) {
            for (ElementFace face : element.faces().values()) {
                ModelTexture texture = model.texture(slotName(face));
                if (texture != null && texture.forceTranslucent()) {
                    return ImageUtil.Transparency.TRANSLUCENT;
                }

                if (texture != null && texture.key() != null) {
                    transparency = max(transparency, transparency(texture.key()));
                }
            }
        }

        return transparency;
    }

    private ImageUtil.Transparency transparency(Key key) {
        return this.transparencies.computeIfAbsent(key, k -> {
            Texture texture = this.context.allAssets().texture(k);
            return texture == null ? ImageUtil.Transparency.OPAQUE : ImageUtil.transparency(texture.data());
        });
    }

    private static ImageUtil.Transparency max(ImageUtil.Transparency a, ImageUtil.Transparency b) {
        return a.compareTo(b) > 0 ? a : b;
    }

    private static String slotName(ElementFace face) {
        String texture = face.texture();
        return texture.startsWith("#") ? texture.substring(1) : texture;
    }

    /**
     * A model that is drawn in some states of a block, or for its item.
     */
    private record Part(@NotNull BlockModel model, @NotNull ModelRotation rotation, @NotNull List<Variant> variants, @NotNull BlockTints tints) {
        private static final Part MISSING = new Part(BlockModel.MISSING, ModelRotation.NONE, List.of(), new BlockTints(List.of(), BlockTint.NONE, false));

        private List<Element> rotatedElements() {
            return ElementBaker.rotate(this.model.elements(), this.rotation);
        }
    }

    /**
     * The texture slots of a geometry. Bedrock sets some things for a slot that Java sets for each model or face,
     * so slots are split if they are used in different ways.
     */
    private record Slots(@NotNull Map<String, BlockTexture> textures) {
        private Slots() {
            this(new HashMap<>());
        }

        private String slot(String name, BlockTexture texture) {
            String slot = name;
            for (int i = 2; !this.textures.computeIfAbsent(slot, key -> texture).equals(texture); i++) {
                slot = name + "_" + i;
            }

            return slot;
        }
    }
}
