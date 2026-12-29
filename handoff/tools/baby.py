R='/home/user/Hydraulic/shared/src/'
M=R+'main/java/org/geysermc/hydraulic/entity/'
def edit(f,*p):
    s=open(f).read()
    for a,b in p:
        assert s.count(a)==1,(f,a,s.count(a)); s=s.replace(a,b)
    open(f,'w').write(s)

edit(M+'CustomEntity.java',
(''' * @param animation the animation its model's code was compiled to, or null if there is none
''',''' * @param animation the animation its model's code was compiled to, or null if there is none
 * @param baby what its babies are drawn with, or null if it's the same as for adults
'''),
('@Nullable CompiledAnimation animation, @Nullable Value texture,','@Nullable CompiledAnimation animation, @Nullable Baby baby, @Nullable Value texture,'),
(''') {
}
''',''') {
    /**
     * Gets every geometry the entity type is drawn with.
     *
     * @return the models
     */
    @NotNull
    public List<JavaEntityModel> models() {
        return this.baby == null ? List.of(this.model) : List.of(this.model, this.baby.model());
    }

    /**
     * Gets the entity properties its animations read.
     *
     * @return the properties
     */
    @NotNull
    public List<StateProperty> properties() {
        return Stream.of(this.animation, this.baby == null ? null : this.baby.animation())
                .filter(Objects::nonNull)
                .flatMap(animation -> animation.properties().stream())
                .distinct()
                .toList();
    }

    /**
     * What babies are drawn with.
     *
     * @param model the geometry they are drawn with
     * @param animation the animation its model's code was compiled to, or null if there is none
     */
    public record Baby(@NotNull JavaEntityModel model, @Nullable CompiledAnimation animation) {
    }
}
'''),
('import org.geysermc.hydraulic.entity.animation.ModelBinding;\n','import org.geysermc.hydraulic.entity.animation.ModelBinding;\nimport org.geysermc.hydraulic.entity.animation.StateProperty;\n'),
('import java.util.List;\n','import java.util.List;\nimport java.util.Objects;\nimport java.util.stream.Stream;\n'))

edit(M+'JavaEntityModel.java',
('''    /**
     * A part of a model, as a part definition adds it.
''','''    /**
     * Scales the model about the point it stands on.
     *
     * @param factor how much larger it gets
     * @return the scaled model
     */
    @NotNull
    public JavaEntityModel scaled(float factor) {
        return new JavaEntityModel(this.namespace, this.path, this.layer, this.textureWidth, this.textureHeight, this.parts, this.scale * factor);
    }

    /**
     * A part of a model, as a part definition adds it.
'''))

edit(M+'RendererSummary.java',
('''    /**
     * Gets everything the renderer's model may be created in, most likely first.
     *
     * @return the values
     */
    @NotNull
    List<Value> modelSources() {
''','''    /**
     * Gets everything the renderer's model may be created in, most likely first.
     *
     * @param baby whether to get the model of babies rather than of adults
     * @return the values
     */
    @NotNull
    List<Value> modelSources(boolean baby) {
'''),
('''        return sources;
    }
''','''        sources.replaceAll(source -> Values.map(source, value -> chooseByAge(value, baby)));
        return sources;
    }

    @NotNull
    private static Value chooseByAge(@NotNull Value value, boolean baby) {
        Boolean choice = value instanceof Value.Conditional conditional ? answer(conditional.condition(), baby) : null;
        return choice == null ? value : choice ? ((Value.Conditional) value).then() : ((Value.Conditional) value).otherwise();
    }

    // Answers a condition that depends on the entity's age, or gives null if it takes more to know
    @Nullable
    private static Boolean answer(@NotNull Value condition, boolean baby) {
        return switch (condition) {
            case Value.InstanceField(Value _, String _, String field) when field.equals(IS_BABY) -> baby;
            case Value.Operation(Value.Operator operator, List<Value> operands) when operator == Value.Operator.LOGICAL_NOT -> {
                Boolean negated = answer(operands.getFirst(), baby);
                yield negated == null ? null : !negated;
            }

            // Such as renderers that check whether they have a model for babies at all
            case Value.Operation(Value.Operator operator, List<Value> operands) when operator == Value.Operator.LOGICAL_AND ->
                    operands.stream().map(operand -> answer(operand, baby)).anyMatch(Boolean.FALSE::equals) ? false : null;
            default -> null;
        };
    }
'''),
('''    private static final Value COLLECTOR = new Value.Parameter(2);
''','''    private static final Value COLLECTOR = new Value.Parameter(2);
    private static final String IS_BABY = "isBaby";
'''))

edit(M+'animation/AnimationCompiler.java',
('''     * @param name the animation's identifier
     * @param setupAnim the summary''','''     * @param name the animation's identifier
     * @param variables what the names of the variables it uses start with, unique among the animations of an entity
     * @param setupAnim the summary'''),
('public static CompiledAnimation compile(@NotNull String name, @NotNull Summary setupAnim, @NotNull BoneMap bones, float scale,',
 'public static CompiledAnimation compile(@NotNull String name, @NotNull String variables, @NotNull Summary setupAnim, @NotNull BoneMap bones, float scale,'),
('new Inputs(bones, state), VARIABLE_PREFIX)','new Inputs(bones, state), variables)'),
('''        List<String> variables = new ArrayList<>(compiler.variables());
        variables.addAll(preAnimation);
''','''        List<String> statements = new ArrayList<>(compiler.variables());
        statements.addAll(preAnimation);
'''),
('        variables.forEach(variable -> output.append(variable).append(\' \'));\n',"        statements.forEach(statement -> output.append(statement).append(' '));\n"),
('new CompiledAnimation(name, compiled, variables, initialize','new CompiledAnimation(name, compiled, statements, initialize'),
('keyframe(use, keyframes.size(), prefix, compiler,','keyframe(use, keyframes.size(), prefix, variables, compiler,'),
('int index, @NotNull String prefix, @NotNull MolangCompiler compiler,','int index, @NotNull String prefix, @NotNull String variables, @NotNull MolangCompiler compiler,'),
('"v." + VARIABLE_PREFIX + "_k" + index + "_start"','"v." + variables + "_k" + index + "_start"'),
('"v." + VARIABLE_PREFIX + "_k" + index + "_last"','"v." + variables + "_k" + index + "_last"'),
('    private static final String VARIABLE_PREFIX = "hyd";\n',''))

edit(M+'EntityScanner.java',
('''                Summary extract = renderer.summary() == null ? null : renderer.summary().extract();
                int reserved = renderer.textures().size() > 1 ? 1 : 0;
                float turn = AbstractBoat.class.isAssignableFrom(EntityClasses.load(renderer.entityClass())) ? RendererPose.BOAT_TURN : 0;
                RendererPose pose = renderer.summary() == null || renderer.summary().pose() == null
                        ? new RendererPose(model, Map.of())
                        : RendererPose.of(id, model, renderer.summary().pose(), renderer.summary().living(), turn);
                CompiledAnimation animation = this.animation(vm, renderer, binding, model, pose, reserved, defaults);
                entities.add(new CustomEntity(id, pose.model(), renderer.textures(), binding, animation, this.texture(id, renderer, extract),
                        animation == null || renderer.entityClass() == null ? List.of() : clientCalls(vm, renderer.entityClass()))
                );
''','''                ModelBinding babyBinding = pickModelBinding(renderer.babyBindings(), layers);
                JavaEntityModel baby = babyBinding == null || babyBinding.equals(binding) || !AgeableMob.class.isAssignableFrom(EntityClasses.load(renderer.entityClass()))
                        ? null
                        : layers.get(layerKey(babyBinding.namespace(), babyBinding.path(), babyBinding.layer()));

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
'''),
('''        List<Value> sources = new ArrayList<>(summary.modelSources());
        sources.add(constructed);
        List<ModelBinding> bindings = ModelBinding.of(this.context, sources);
''','''        List<ModelBinding> bindings = this.bindings(summary, constructed, false);
'''),
('trace.returned())));\n        }\n\n        RendererSummary','trace.returned())), List.of());\n        }\n\n        RendererSummary'),
('''        return new Renderer(type.id(), entityClass, constructed, summary, textures, bindings);
    }
''','''        return new Renderer(type.id(), entityClass, constructed, summary, textures, bindings, this.bindings(summary, constructed, true));
    }

    @NotNull
    private List<ModelBinding> bindings(@NotNull RendererSummary renderer, @NotNull Value.Constructed constructed, boolean baby) {
        List<Value> sources = new ArrayList<>(renderer.modelSources(baby));
        sources.add(constructed);
        return ModelBinding.of(this.context, sources);
    }
'''),
('''    @Nullable
    private CompiledAnimation animation(@NotNull VirtualMachine vm, @NotNull Renderer renderer, @Nullable ModelBinding binding,
                                        @NotNull JavaEntityModel model, @NotNull RendererPose pose, int reserved,
                                        @NotNull RenderStateDefaults defaults) {
        Identifier id = renderer.id();
''','''    @NotNull
    private CustomEntity entity(@NotNull VirtualMachine vm, @NotNull Renderer renderer, @Nullable ModelBinding binding, @NotNull JavaEntityModel model,
                                @Nullable ModelBinding babyBinding, @Nullable JavaEntityModel babyModel, @NotNull StateProperties state) {
        Identifier id = renderer.id();
        RendererPose pose = pose(renderer, model);
        CompiledAnimation animation = this.animation(vm, renderer, binding, model, pose, "", state);

        CustomEntity.Baby baby = null;
        if (babyModel != null) {
            // Geyser makes babies smaller, which their own model already is
            babyModel = babyModel.scaled(1 / BABY_SCALE);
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
'''),
('''.replace('/', '.') + ".setup";
        BoneMap bones = BoneMap.of(constructor, model);
        Summary extract = renderer.summary() == null ? null : renderer.summary().extract();
        boolean living = renderer.summary() == null || renderer.summary().living();
        StateProperties state = new StateProperties(id.getNamespace(), extract, reserved, defaults, living);
        CompiledAnimation animation = AnimationCompiler.compile(name, setupAnim, bones, model.scale(), pose.channels(), state, this.logger);
        if (animation != null && state.overLimit(animation.properties())) {
            this.logger.debug("{} needs {} properties, more than an entity may have, so some parts are left still", id, animation.properties().size());
            state.restrict(animation.properties());
            animation = AnimationCompiler.compile(name, setupAnim, bones, model.scale(), pose.channels(), state, this.logger);
        }

        if (animation == null && living) {
            animation = AnimationCompiler.compile(name, VanillaWalk''','''.replace('/', '.') + (suffix.isEmpty() ? "" : "." + suffix) + ".setup";
        String variables = VARIABLES + suffix;
        BoneMap bones = BoneMap.of(constructor, model);
        CompiledAnimation animation = AnimationCompiler.compile(name, variables, setupAnim, bones, model.scale(), pose.channels(), state, this.logger);
        if (animation == null && (renderer.summary() == null || renderer.summary().living())) {
            animation = AnimationCompiler.compile(name, variables, VanillaWalk'''),
('@NotNull List<String> textures, @NotNull List<ModelBinding> bindings\n','@NotNull List<String> textures, @NotNull List<ModelBinding> bindings,\n                            @NotNull List<ModelBinding> babyBindings\n'),
('''    private static final Summary NOTHING =''','''    private static final String VARIABLES = "hyd";
    private static final String BABY = "baby";
    // How large Geyser makes the babies of modded entities
    private static final float BABY_SCALE = 0.5f;
    private static final Summary NOTHING ='''))

T=R+'test/java/org/geysermc/hydraulic/entity/animation/'
edit(T+'KeyframeDefinitionTest.java',('compile("animation.test.setup", setupAnim','compile("animation.test.setup", "hyd", setupAnim'))
edit(T+'AnimationCompilerTest.java',('compile("animation." + entity.id().getPath(), setupAnim','compile("animation." + entity.id().getPath(), "hyd", setupAnim'))
edit(T+'VanillaWalkTest.java',('compile("animation.horse", VanillaWalk','compile("animation.horse", "hyd", VanillaWalk'))
