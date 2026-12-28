package org.geysermc.hydraulic.block;

import com.google.gson.JsonObject;
import net.kyori.adventure.key.Key;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.geysermc.hydraulic.pack.PackLogListener;
import org.geysermc.hydraulic.pack.context.PackPreProcessContext;
import org.geysermc.hydraulic.util.GeoUtil;
import org.geysermc.hydraulic.util.ImageUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.blockstate.MultiVariant;
import team.unnamed.creative.blockstate.Variant;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.model.ModelTexture;
import team.unnamed.creative.texture.Texture;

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
 * Works out how to show the blocks of a mod on Bedrock from their blockstates and models,
 * and collects what the mod's pack needs for that.
 */
public final class BlockModelConverter {
    // The material instance used for particles, and for every face without its own material instance
    private static final String DEFAULT_MATERIAL = "*";
    private static final Vector3Float CUBE_SIZE = new Vector3Float(16, 16, 16);

    private final PackPreProcessContext<?> context;
    private final TerrainAtlas atlas;

    private final Map<Key, BlockModel> models = new HashMap<>();
    private final Map<Key, ImageUtil.Transparency> transparencies = new HashMap<>();
    private final Map<Key, List<Element>> geometries = new LinkedHashMap<>();
    // Culling rule identifier -> culling rules
    private final Map<String, JsonObject> cullingRules = new HashMap<>();

    public BlockModelConverter(@NotNull PackPreProcessContext<?> context) {
        this.context = context;
        this.atlas = new TerrainAtlas(context.allAssets());
    }

    /**
     * Gets the elements for every geometry the converted blocks use.
     *
     * @return the elements, by the key of the model to put them in
     */
    @NotNull
    public Map<Key, List<Element>> geometries() {
        return Collections.unmodifiableMap(this.geometries);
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

        Map<List<MultiVariant>, List<Part>> variantParts = new HashMap<>();
        StateValues<List<Part>> parts = StateValues.of(block, state -> {
            if (state.getRenderShape() == RenderShape.INVISIBLE) {
                return List.of();
            }

            return definition == null ? List.of(Part.MISSING) : variantParts.computeIfAbsent(definition.variants(state), variants -> parts(id, variants));
        });
        if (parts.values().stream().anyMatch(stateParts -> stateParts.size() > 1)) {
            return combineParts(id, block, parts);
        }

        if (block instanceof LiquidBlock) {
            return new BlockVisuals(StateValues.of(block, state -> fluid(state, parts.get(state))), Set.of());
        }

        Map<List<Part>, BlockVisual> visuals = new HashMap<>();
        return new BlockVisuals(StateValues.of(block, state -> {
            BlockVisual visual = visuals.computeIfAbsent(parts.get(state), stateParts -> single(block, stateParts.isEmpty() ? null : stateParts.getFirst()));
            return visual.geometry() == BlockGeometry.FULL_CUBE ? visual.withGeometry(cube(state)) : visual;
        }), Set.of());
    }

    /**
     * Gets the full cube geometry that hides the same faces as Java when the block is next to others.
     */
    private static BlockGeometry cube(BlockState state) {
        if (state.getBlock() instanceof LeavesBlock) {
            return BlockGeometry.LEAVES_CUBE;
        }

        boolean hiddenAgainstItself = Arrays.stream(Direction.values()).allMatch(direction -> state.skipRendering(state, direction));
        return hiddenAgainstItself ? BlockGeometry.GLASS_CUBE : BlockGeometry.FULL_CUBE;
    }

    private List<Part> parts(Identifier block, List<MultiVariant> variants) {
        List<Part> parts = new ArrayList<>();
        for (MultiVariant multiVariant : variants) {
            if (multiVariant.variants().isEmpty()) {
                continue;
            }

            // Geometry and rotation come from the most common variant, see TextureVariations for the rest
            Variant variant = Collections.max(multiVariant.variants(), Comparator.comparingInt(Variant::weight));
            BlockModel model = model(variant.model());
            if (model == BlockModel.MISSING) {
                this.context.logger().warn("Missing model {} for block {}", variant.model(), block);
            }

            parts.add(new Part(model, Math.floorMod(variant.x(), 360), Math.floorMod(variant.y(), 360), variant.uvLock(), multiVariant.variants()));
        }

        return parts;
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
        BlockModel model = part == null ? BlockModel.MISSING : part.model();
        if (part == null || model.elements().isEmpty()) {
            return new BlockVisual(BlockGeometry.EMPTY, 0, 0, Map.of(DEFAULT_MATERIAL, particle(model, List.of())), ImageUtil.Transparency.OPAQUE);
        }

        // Rotating the whole block would also rotate its textures, so the rotation has to be part of the geometry for uvlock
        List<Element> elements = part.uvLock() ? part.rotatedElements() : model.elements();
        int rotX = part.uvLock() ? 0 : part.x();
        int rotY = part.uvLock() ? 0 : part.y();

        Map<String, String> variations = TextureVariations.collect(part.variants(), this::model, this.context.allAssets(), this.atlas);
        Map<CubeFace, ElementFace> cube = fullCube(elements);
        if (cube != null) {
            Map<String, BlockTexture> textures = new HashMap<>();
            cube.forEach((direction, face) -> textures.put(direction.name().toLowerCase(Locale.ROOT), texture(model, variations, elements.getFirst(), face)));

            // Faces without their own material use the default one
            BlockTexture particle = particle(model, textures.values());
            textures.values().removeIf(particle::equals);
            textures.put(DEFAULT_MATERIAL, particle);
            return new BlockVisual(BlockGeometry.FULL_CUBE, rotX, rotY, textures, transparency(model));
        }

        Slots slots = new Slots();
        List<Element> slotted = elements.stream().map(element -> withSlots(slots, model, variations, element)).toList();

        Key key = part.uvLock() ? part.rotatedKey() : model.elementsKey();
        slots.textures().put(DEFAULT_MATERIAL, particle(model, slots.textures().values()));
        BlockGeometry geometry = new BlockGeometry(addGeometry(key, slotted), block instanceof LeavesBlock ? addLeavesCulling(key, slotted) : null);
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

                elements.add(withSlots(slots, part.model(), Map.of(), element));
            }

            transparency = max(transparency, transparency(part.model()));
        }

        Part particlePart = Stream.concat(stateParts.defaultValue().stream(), parts.stream()).findFirst().orElseThrow();
        if (elements.isEmpty()) {
            BlockVisual empty = single(block, particlePart);
            return new BlockVisuals(StateValues.of(block, state -> empty), Set.of());
        }

        String geometry = addGeometry(Key.key(id.getNamespace(), "multipart/" + id.getPath()), elements);
        slots.textures().put(DEFAULT_MATERIAL, particle(particlePart.model(), slots.textures().values()));
        BlockVisual visual = new BlockVisual(new BlockGeometry(geometry, null, boneVisibility), 0, 0, slots.textures(), transparency);
        return new BlockVisuals(StateValues.of(block, state -> visual), boneProperties);
    }

    /**
     * Fluids have no block model, so use the shared geometry for the fluid height. Their
     * textures are registered client side, so guess them from the particle texture.
     */
    private BlockVisual fluid(BlockState state, List<Part> parts) {
        ModelTexture particle = parts.isEmpty() ? null : parts.getFirst().model().texture(BlockModel.PARTICLE);
        if (particle == null || particle.key() == null) {
            return single(state.getBlock(), Part.MISSING);
        }

        Key still = particle.key();
        String path = still.value();
        Key flow = path.endsWith("_still") ? Key.key(still.namespace(), path.substring(0, path.length() - "_still".length()) + "_flow") : still;
        BlockTexture stillTexture = new BlockTexture(this.atlas.add(still), false, true, true, false);
        BlockTexture flowTexture = new BlockTexture(this.atlas.add(flow), false, true, true, false);

        BlockGeometry geometry = new BlockGeometry(GeoUtil.fluidGeometry(state.getValue(LiquidBlock.LEVEL)), CullingRules.FLUID);
        return new BlockVisual(geometry, 0, 0, Map.of(DEFAULT_MATERIAL, flowTexture, "up", stillTexture, "down", stillTexture), transparency(still));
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
    private String addGeometry(Key key, List<Element> elements) {
        this.geometries.putIfAbsent(key, elements);
        return "geometry." + GeoUtil.geometryName(key);
    }

    private String addLeavesCulling(Key key, List<Element> elements) {
        String identifier = CullingRules.identifier(key);
        this.cullingRules.computeIfAbsent(identifier, id -> CullingRules.leaves(id, elements));
        return identifier;
    }

    private Element withSlots(Slots slots, BlockModel model, Map<String, String> variations, Element element) {
        Map<CubeFace, ElementFace> faces = new EnumMap<>(CubeFace.class);
        // The names have to stay the same after a restart, so don't rely on the order of the element's map
        for (CubeFace direction : CubeFace.values()) {
            ElementFace face = element.faces().get(direction);
            if (face != null) {
                String slot = slots.slot(slotName(face), texture(model, variations, element, face));
                faces.put(direction, ElementFace.face(face.uv(), "#" + slot, face.cullFace(), face.rotation(), face.tintIndex()));
            }
        }

        return element.toBuilder().faces(faces).build();
    }

    private BlockTexture texture(BlockModel model, Map<String, String> variations, Element element, ElementFace face) {
        String slot = slotName(face);
        String variation = variations.get(slot);
        return new BlockTexture(
                variation != null ? variation : textureId(model, slot),
                face.tintIndex() != ElementFace.DEFAULT_TINT_INDEX,
                element.shade(),
                model.ambientOcclusion(),
                variation != null
        );
    }

    /**
     * Gets the texture that is used for particles.
     */
    private BlockTexture particle(BlockModel model, Collection<BlockTexture> textures) {
        String id = textureId(model, BlockModel.PARTICLE);
        return textures.stream()
                .filter(texture -> texture.id().equals(id)) // Particles are tinted like the block is
                .findFirst()
                .orElseGet(() -> new BlockTexture(id, false, true, model.ambientOcclusion(), false));
    }

    private String textureId(BlockModel model, String slot) {
        ModelTexture texture = model.texture(slot);
        return texture == null || texture.key() == null ? TerrainAtlas.MISSING : this.atlas.add(texture.key());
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
     * A model that is drawn in some states of a block.
     */
    private record Part(@NotNull BlockModel model, int x, int y, boolean uvLock, @NotNull List<Variant> variants) {
        private static final Part MISSING = new Part(BlockModel.MISSING, 0, 0, false, List.of());

        private List<Element> rotatedElements() {
            return ElementBaker.rotate(this.model.elements(), this.x, this.y, this.uvLock);
        }

        private Key rotatedKey() {
            Key key = this.model.elementsKey();
            return this.x == 0 && this.y == 0 ? key : Key.key(key.namespace(), key.value() + "_uvlock_x" + this.x + "_y" + this.y);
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
