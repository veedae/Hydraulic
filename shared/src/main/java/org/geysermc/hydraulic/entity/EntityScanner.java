package org.geysermc.hydraulic.entity;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.Item;
import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.Conduits;
import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Trace;
import org.geysermc.conduit.Value;
import org.geysermc.conduit.VirtualMachine;
import org.geysermc.conduit.VirtualMachineFactory;
import org.geysermc.conduit.asm.CallScanner;
import org.geysermc.conduit.asm.ConduitClassLoader;
import org.geysermc.hydraulic.entity.animation.AnimationCompiler;
import org.geysermc.hydraulic.entity.animation.AnimationStates;
import org.geysermc.hydraulic.entity.animation.AnimationCompiler.CompiledAnimation;
import org.geysermc.hydraulic.entity.animation.BoneMap;
import org.geysermc.hydraulic.entity.animation.ModelBinding;
import org.geysermc.hydraulic.entity.animation.RenderStateDefaults;
import org.geysermc.hydraulic.entity.animation.StateProperties;
import org.geysermc.hydraulic.entity.animation.Values;
import org.geysermc.hydraulic.entity.animation.VanillaWalk;
import org.geysermc.hydraulic.entity.conduit.EntityTypeBuild;
import org.geysermc.hydraulic.entity.conduit.LivingEntityRenderer;
import org.geysermc.hydraulic.entity.conduit.ModelLayerLocation;
import org.geysermc.hydraulic.entity.conduit.ModelLayerRegistration;
import org.geysermc.hydraulic.entity.geckolib.GeckoLibEntity;
import org.geysermc.hydraulic.entity.geckolib.GeckoLibScanner;
import org.geysermc.hydraulic.entity.layer.LayerBuilder;
import org.geysermc.hydraulic.entity.runtime.ClientCall;
import org.geysermc.hydraulic.entity.vanilla.VanillaModels;
import org.geysermc.hydraulic.renderer.RendererScanner;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Scans a mod's jars for its entity types, the renderers registered for them, and the model
 * layers those renderers draw with.
 */
public final class EntityScanner {
    private static final String CONSTRUCTOR = "<init>";
    private static final String RENDERER_PROVIDER = "net/minecraft/client/renderer/entity/EntityRendererProvider";
    private static final String DEFAULT_LAYER = "main";
    private static final String VARIABLES = "hyd";
    private static final String BABY = "baby";
    private static final Summary NOTHING = new Summary(null, List.of(), List.of());
    private static final String IS_CLIENT_SIDE = "isClientSide";
    private static final Set<String> STATE_CALLS = Set.of("start", "startIfStopped", "animateWhen", "stop", "fastForward");

    private final ConduitContext context;
    private final Logger logger;
    private final Collection<String> textures;
    private final BiFunction<Identifier, Value, Item> shownItems;
    private final List<GeckoLibEntity> geckoLibEntities = new ArrayList<>();
    private final List<SpriteEntity> spriteEntities = new ArrayList<>();
    private final Map<Identifier, String> entityClasses = new HashMap<>();

    public EntityScanner(@NotNull ConduitContext context, @NotNull Logger logger) {
        this(context, logger, List.of(), (_, _) -> null);
    }

    /**
     * @param context the mod to scan
     * @param logger the logger
     * @param textures every texture there is, as {@code namespace:path}
     * @param shownItems gets the item an entity type is drawn as from what its renderer asks it for, or null if it has none
     */
    public EntityScanner(@NotNull ConduitContext context, @NotNull Logger logger, @NotNull Collection<String> textures, @NotNull BiFunction<Identifier, Value, Item> shownItems) {
        this.context = context;
        this.logger = logger;
        this.textures = textures;
        this.shownItems = shownItems;
    }

    /**
     * Runs the scan.
     *
     * @return every entity type that has a renderer drawing a known model layer
     */
    @NotNull
    public List<CustomEntity> scan() {
        this.geckoLibEntities.clear();
        this.spriteEntities.clear();
        this.entityClasses.clear();
        VirtualMachine vm = VirtualMachineFactory.create(this.context).await();
        RenderStateDefaults defaults = RenderStateDefaults.of(this.context, vm);

        RendererScanner scanner = new RendererScanner(this.context, RENDERER_PROVIDER);
        Map<String, JavaEntityModel> layers = this.layers(scanner.layers());

        Map<Identifier, String> types = new HashMap<>();
        for (EntityTypeBuild build : scanner.entityTypes()) {
            String entityClass = EntityTypeResolver.entityClass(build.builder());
            Identifier id = EntityTypeResolver.identifier(build.key());
            if (entityClass != null && id != null) {
                types.putIfAbsent(id, entityClass);
            }
        }

        // Mods that support multiple platforms can register the same renderer for each of them. The last one wins, like on Java
        Map<Identifier, Renderer> renderers = new LinkedHashMap<>();
        EntityTypeResolver resolver = new EntityTypeResolver(vm, this.context, types);
        for (RendererScanner.Renderer registration : scanner.renderers()) {
            try {
                Renderer renderer = this.renderer(vm, registration, resolver);
                if (renderer != null) {
                    renderers.put(renderer.id(), renderer);
                }
            } catch (RuntimeException | LinkageError e) {
                this.logger.warn("Could not read the renderer registered for {}", registration.type(), e);
            }
        }

        this.logger.debug("Scan captured {} layer(s), {} entity type(s) and {} renderer(s)", layers.size(), types.size(), renderers.size());

        List<CustomEntity> entities = new ArrayList<>();
        for (Renderer renderer : renderers.values()) {
            // One entity the scan can't follow shouldn't cost the mod its others
            try {
                Identifier id = renderer.id();
                if (renderer.entityClass() != null) {
                    this.entityClasses.put(id, renderer.entityClass());
                }

                ModelBinding binding = pickModelBinding(renderer.bindings(), layers);
                if (binding == null && renderer.constructed() != null) {
                    GeckoLibEntity geckoLib = GeckoLibScanner.scan(vm, this.context, id, renderer.constructed(), this.logger);
                    if (geckoLib != null) {
                        this.geckoLibEntities.add(geckoLib);
                        continue;
                    }
                }

                JavaEntityModel model = binding != null
                        ? model(binding, layers)
                        : layers.get(layerKey(id.getNamespace(), id.getPath(), DEFAULT_LAYER));

                SpriteEntity sprite = model != null || renderer.summary() == null ? null : SpriteEntity.read(vm, id, renderer.entityClass(), renderer.summary(), this.shownItems);
                if (sprite != null) {
                    this.spriteEntities.add(sprite);
                    continue;
                }

                if (model == null) {
                    this.logger.debug("Could not find the model layer {} draws {} with", renderer.entityClass(), id);
                    continue;
                }

                ModelBinding babyBinding = pickModelBinding(renderer.babyBindings(), layers);
                JavaEntityModel baby = babyBinding == null || babyBinding.equals(binding) || !AgeableMob.class.isAssignableFrom(EntityClasses.load(renderer.entityClass()))
                        ? null
                        : model(babyBinding, layers);

                Summary extract = renderer.summary() == null ? null : renderer.summary().extract();
                boolean living = renderer.summary() == null || renderer.summary().living();
                StateProperties state = new StateProperties(id.getNamespace(), extract, renderer.textures().size() > 1 ? 1 : 0, defaults, living);
                CustomEntity entity = this.entity(vm, renderer, binding, model, babyBinding, baby, state);
                if (state.overLimit(entity.properties())) {
                    this.logger.debug("{} needs {} properties, more than an entity may have, so some parts are left still", id, entity.properties().size());
                    state.restrict(entity.properties());
                    entity = this.entity(vm, renderer, binding, model, babyBinding, baby, state);
                }

                entities.add(entity);
            } catch (RuntimeException | LinkageError e) {
                this.logger.warn("Could not convert {}", renderer.id(), e);
            }
        }

        return entities;
    }

    /**
     * Gets the class each entity type the last scan found a renderer for is made from.
     *
     * @return the name of each entity type's class
     */
    @NotNull
    public Map<Identifier, String> entityClasses() {
        return this.entityClasses;
    }

    /**
     * Gets the entities the last scan found drawn by GeckoLib renderers, which {@link #scan} leaves out.
     *
     * @return the entities
     */
    @NotNull
    public List<GeckoLibEntity> geckoLibEntities() {
        return this.geckoLibEntities;
    }

    /**
     * Gets the entities the last scan found drawn without a model, which {@link #scan} leaves out.
     *
     * @return the entities
     */
    @NotNull
    List<SpriteEntity> spriteEntities() {
        return this.spriteEntities;
    }

    @NotNull
    private Map<String, JavaEntityModel> layers(@NotNull List<ModelLayerRegistration> registrations) {
        Map<String, JavaEntityModel> layers = new HashMap<>();
        LayerBuilder builder = new LayerBuilder(this.context.classLoader());
        for (ModelLayerRegistration registration : registrations) {
            ModelLayerLocation location = registration.location();
            try {
                JavaEntityModel model = builder.build(registration.definition()).build(location.model().namespace(), location.model().path(), location.layer());
                layers.put(layerKey(model.namespace(), model.path(), model.layer()), model);

                this.logger.debug("Built {}:{} layer={} texture={}x{} parts={}",
                    model.namespace(), model.path(), model.layer(),
                    model.textureWidth(), model.textureHeight(), model.parts().size());
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                this.logger.warn("Could not build the model layer {}:{}#{}", location.model().namespace(), location.model().path(), location.layer(), e);
            }
        }

        return layers;
    }

    /**
     * Follows what makes a renderer.
     *
     * @param provider what makes the renderer
     * @return the renderer it returns, or the provider itself if that isn't known. Null if there is nothing to follow.
     */
    @Nullable
    private Trace create(@NotNull Value provider) {
        ConduitClassLoader loader = this.context.classLoader();
        if (!(provider instanceof Value.Lambda lambda)) {
            return new Trace(provider, List.of(), loader);
        }
        if (CONSTRUCTOR.equals(lambda.implMethod())) {
            return new Trace(new Value.Constructed(lambda.implOwner(), lambda.captures()), List.of(), loader);
        }

        // The first capture of a method that isn't static is what it's called on
        List<Value> args = lambda.captures();
        Value receiver = null;
        if (!lambda.implStatic()) {
            if (args.isEmpty()) {
                return null;
            }
            receiver = args.getFirst();
            args = args.subList(1, args.size());
        }
        Trace trace = new CallScanner(loader, (_, _, _) -> false, _ -> {}).traceCall(lambda.implOwner(), lambda.implMethod(), receiver, args);
        return trace == null || trace.returned() == null ? new Trace(provider, trace == null ? List.of() : trace.calls(), loader) : trace;
    }

    @Nullable
    private Renderer renderer(@NotNull VirtualMachine vm, @NotNull RendererScanner.Renderer registration, @NotNull EntityTypeResolver types) {
        EntityTypeResolver.Type type = types.resolve(registration.type());
        Trace trace = this.create(registration.provider());
        if (type == null || trace == null) {
            this.logger.debug("Renderer registration for {} could not be resolved", registration.type());
            return null;
        }

        String entityClass = type.entityClass();
        List<String> textures = List.of();
        LivingEntityRenderer renderer = trace.as(LivingEntityRenderer.class);
        if (renderer != null) {
            // A renderer shared between entities only knows its entity as a type variable.
            textures = parseValidTextures((entityClass == null ? renderer : Conduits.withTypeArgument(renderer, entityClass)).getTextureLocation());
        }

        if (!(trace.returned() instanceof Value.Constructed constructed)) {
            this.logger.debug("Renderer for {} is not constructed directly: {}", type.id(), trace.returned());
            return new Renderer(type.id(), entityClass, null, null, textures, ModelBinding.of(this.context, List.of(trace.returned())), List.of());
        }

        RendererSummary summary = new RendererReader(vm, this.context).read(constructed);
        List<ModelBinding> bindings = this.bindings(summary, constructed, false);
        if (textures.isEmpty()) {
            textures = this.textures(type.id(), summary);
        }

        this.logger.debug("Renderer for {}: class={} textures={} models={}", type.id(), summary.rendererClass(), textures, bindings);
        return new Renderer(type.id(), entityClass, constructed, summary, textures, bindings, this.bindings(summary, constructed, true));
    }

    @NotNull
    private List<ModelBinding> bindings(@NotNull RendererSummary renderer, @NotNull Value.Constructed constructed, boolean baby) {
        List<Value> sources = new ArrayList<>(renderer.modelSources(baby));
        sources.add(constructed);
        return ModelBinding.of(this.context, sources);
    }

    @NotNull
    private List<String> textures(@NotNull Identifier id, @NotNull RendererSummary renderer) {
        List<String> textures = renderer.texture() == null ? List.of() : TextureTemplates.expand(renderer.texture(), this.textures);
        if (textures.isEmpty() && renderer.texture() != null) {
            Value fromEntity = new StateProperties(id.getNamespace(), renderer.extract(), 0).fromEntity(renderer.texture());
            textures = fromEntity == null ? List.of() : TextureTemplates.expand(fromEntity, this.textures);
            if (!textures.isEmpty() && !TextureTemplates.coversAll(fromEntity)) {
                // The entity tells which one it is while the server runs, which has to be one of these. The first is used until then
                List<String> named = TextureTemplates.named(id, this.textures);
                Set<String> candidates = new LinkedHashSet<>(textures);
                candidates.retainAll(named);
                candidates.addAll(named);
                candidates.addAll(textures);
                textures = List.copyOf(candidates);
            }
        }

        if (textures.isEmpty()) {
            this.logger.debug("Could not work out the textures of {} from {}", id, renderer.texture());
            textures = TextureTemplates.named(id, this.textures);
        }

        return textures;
    }

    @Nullable
    private static ModelBinding pickModelBinding(@NotNull List<ModelBinding> bindings, @NotNull Map<String, JavaEntityModel> layers) {
        for (ModelBinding binding : bindings) {
            JavaEntityModel model = layers.get(layerKey(binding.namespace(), binding.path(), binding.layer()));
            if (model != null && !model.parts().isEmpty()) {
                return binding;
            }
        }

        return bindings.isEmpty() ? null : bindings.getFirst();
    }

    @Nullable
    private Value texture(@NotNull Identifier id, @NotNull Renderer renderer, @Nullable Summary extract) {
        if (renderer.textures().size() < 2 || renderer.summary() == null || renderer.summary().texture() == null) {
            return null;
        }

        Value fromEntity = new StateProperties(id.getNamespace(), extract, 0).fromEntity(renderer.summary().texture());
        if (fromEntity == null) {
            this.logger.debug("Could not work out how {} picks between its textures", id);
        }

        return fromEntity;
    }

    @Nullable
    private static JavaEntityModel model(@NotNull ModelBinding binding, @NotNull Map<String, JavaEntityModel> layers) {
        JavaEntityModel model = layers.get(layerKey(binding.namespace(), binding.path(), binding.layer()));
        return model != null ? model : VanillaModels.get().location(binding.namespace(), binding.path(), binding.layer());
    }

    @NotNull
    private CustomEntity entity(@NotNull VirtualMachine vm, @NotNull Renderer renderer, @Nullable ModelBinding binding, @NotNull JavaEntityModel model,
                                @Nullable ModelBinding babyBinding, @Nullable JavaEntityModel babyModel, @NotNull StateProperties state) {
        Identifier id = renderer.id();
        RendererPose pose = pose(renderer, model);
        CompiledAnimation animation = this.animation(vm, renderer, binding, model, pose, "", state);

        CustomEntity.Baby baby = null;
        if (babyModel != null) {
            RendererPose babyPose = pose(renderer, babyModel);
            baby = new CustomEntity.Baby(babyPose.model(), this.animation(vm, renderer, babyBinding, babyModel, babyPose, BABY, state));
        }

        Summary extract = renderer.summary() == null ? null : renderer.summary().extract();
        boolean animated = animation != null || baby != null && baby.animation() != null;
        return new CustomEntity(id, pose.model(), renderer.textures(), binding, animation, baby, this.texture(id, renderer, extract),
                !animated || renderer.entityClass() == null ? List.of() : clientCalls(vm, renderer.entityClass()));
    }

    @NotNull
    private static RendererPose pose(@NotNull Renderer renderer, @NotNull JavaEntityModel model) {
        if (renderer.summary() == null || renderer.summary().pose() == null) {
            return new RendererPose(model, Map.of());
        }

        float turn = AbstractBoat.class.isAssignableFrom(EntityClasses.load(renderer.entityClass())) ? RendererPose.BOAT_TURN : 0;
        return RendererPose.of(renderer.id(), model, renderer.summary().pose(), renderer.summary().living(), turn);
    }

    @Nullable
    private CompiledAnimation animation(@NotNull VirtualMachine vm, @NotNull Renderer renderer, @Nullable ModelBinding binding, @NotNull JavaEntityModel model,
                                        @NotNull RendererPose pose, @NotNull String suffix, @NotNull StateProperties state) {
        Identifier id = renderer.id();
        Summary constructor = binding == null ? null : vm.summarize(binding.modelClass(), "<init>", null);
        Summary setupAnim = binding == null ? null : vm.summarize(binding.modelClass(), "setupAnim", null);
        if (binding != null && (constructor == null || setupAnim == null)) {
            // Mods' models can leave animating them to the vanilla model they extend
            VanillaModels models = VanillaModels.get();
            String vanilla = VanillaModels.superclass(binding.modelClass(), this.context.classLoader(), name -> models.setupAnim(name) != null);
            constructor = constructor == null && vanilla != null ? models.constructor(vanilla) : constructor;
            setupAnim = setupAnim == null && vanilla != null ? models.setupAnim(vanilla) : setupAnim;
        }

        if (constructor == null || setupAnim == null) {
            this.logger.debug("Could not summarise the model {} draws {} with", binding, id);
            constructor = NOTHING;
            setupAnim = NOTHING;
        } else {
            constructor = VanillaModels.get().inlineSuperCall(constructor, "<init>");
            setupAnim = VanillaModels.get().inlineSuperCall(setupAnim, "setupAnim");
        }

        String name = "animation." + id.getNamespace() + "." + id.getPath().replace('/', '.') + (suffix.isEmpty() ? "" : "." + suffix) + ".setup";
        String variables = VARIABLES + suffix;
        BoneMap bones = BoneMap.of(constructor, model);
        CompiledAnimation animation = AnimationCompiler.compile(name, variables, setupAnim, bones, model.scale(), pose.channels(), state, this.logger);
        if (animation == null && (renderer.summary() == null || renderer.summary().living())) {
            animation = AnimationCompiler.compile(name, variables, VanillaWalk.setupAnim(model), bones, model.scale(), Map.of(), state, this.logger);
        }

        return animation;
    }

    // Animation states are usually only started on the client, so the server repeats those calls itself.
    @NotNull
    private static List<ClientCall> clientCalls(@NotNull VirtualMachine vm, @NotNull String entityClass) {
        Summary tick = vm.summarize(entityClass, "tick", "()V");
        List<ClientCall> calls = new ArrayList<>();
        for (Summary.Invocation invocation : tick == null ? List.<Summary.Invocation>of() : tick.invocations()) {
            if (invocation.call() instanceof Value.InstanceCall(String owner, String name, Value.InstanceField(Value.This _, String _, String _), List<Value> _)
                && AnimationStates.isAnimationState(owner) && STATE_CALLS.contains(name)
                && invocation.condition() != null && Values.contains(invocation.condition(), EntityScanner::isClientSide)) {
                calls.add(new ClientCall(invocation.call(), Values.map(invocation.condition(), value -> isClientSide(value) ? Value.literal(true) : value), null));
            }
        }

        for (Summary.Assignment assignment : tick == null ? List.<Summary.Assignment>of() : tick.assignments()) {
            if (assignment.target() instanceof Value.This && Values.contains(assignment.value(), EntityScanner::isClientSide)) {
                calls.add(new ClientCall(Values.map(assignment.value(), value -> isClientSide(value) ? Value.literal(true) : value), null, assignment.field()));
            }
        }

        return calls;
    }

    private static boolean isClientSide(@NotNull Value value) {
        return value instanceof Value.InstanceCall(String _, String callName, Value _, List<Value> args) && callName.equals(IS_CLIENT_SIDE) && args.isEmpty()
            || value instanceof Value.InstanceField(Value _, String _, String fieldName) && fieldName.equals(IS_CLIENT_SIDE);
    }

    @NotNull
    private static String layerKey(@NotNull String namespace, @NotNull String path, @Nullable String layer) {
        return namespace + ":" + path + "#" + (layer == null || layer.isEmpty() ? DEFAULT_LAYER : layer);
    }

    @NotNull
    private static List<String> parseValidTextures(@NotNull List<org.geysermc.hydraulic.entity.conduit.Identifier> resolved) {
        List<String> out = new ArrayList<>(resolved.size());
        for (org.geysermc.hydraulic.entity.conduit.Identifier texture : resolved) {
            if (texture == null || texture.namespace() == null || texture.path() == null) {
                continue;
            }

            String value = texture.namespace() + ":" + texture.path();
            if (!out.contains(value)) {
                out.add(value);
            }
        }

        return out;
    }

    private record Renderer(@NotNull Identifier id, @Nullable String entityClass, @Nullable Value.Constructed constructed,
                            @Nullable RendererSummary summary, @NotNull List<String> textures, @NotNull List<ModelBinding> bindings,
                            @NotNull List<ModelBinding> babyBindings
    ) {
    }
}
