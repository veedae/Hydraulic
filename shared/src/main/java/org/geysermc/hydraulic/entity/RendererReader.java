package org.geysermc.hydraulic.entity;

import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.Conduits;
import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.geysermc.conduit.VirtualMachine;
import org.geysermc.hydraulic.entity.animation.Values;
import org.geysermc.hydraulic.entity.conduit.ModelLayerLocation;
import org.geysermc.hydraulic.entity.vanilla.VanillaModels;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.ClassEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Reads what a renderer does from its code, including what it inherits from vanilla's renderers.
 */
public final class RendererReader {
    private static final String CONSTRUCTOR = "<init>";
    private static final String SUBMIT_MODEL = "submitModel";
    private static final String MODEL = "model";
    private static final String WITH_PATH = "withPath";
    private static final String GET_PATH = "getPath";
    private static final String SCALE = "scale";
    private static final String SETUP_ROTATIONS = "setupRotations";
    private static final String POSE_STACK = "com/mojang/blaze3d/vertex/PoseStack";
    private static final String ITEM_RENDER_STATE = "net/minecraft/client/renderer/item/ItemStackRenderState";
    private static final String ITEM_DISPLAY_CONTEXT = "net/minecraft/world/item/ItemDisplayContext";
    private static final String IDENTIFIER = "net/minecraft/resources/Identifier";
    private static final String MODEL_LAYER_LOCATION = "net/minecraft/client/model/geom/ModelLayerLocation";
    // Where submitModel takes what it draws the model with
    private static final int TEXTURE_ARGUMENT = 3;
    private static final int MAX_DEPTH = 4;

    private final VirtualMachine vm;
    private final ConduitContext context;

    RendererReader(@NotNull VirtualMachine vm, @NotNull ConduitContext context) {
        this.vm = vm;
        this.context = context;
    }

    /**
     * Reads a renderer.
     *
     * @param renderer the renderer, as constructed by its provider
     * @return what it does
     */
    @NotNull
    RendererSummary read(@NotNull Value.Constructed renderer) {
        String rendererClass = renderer.className();
        Summary constructor = this.vm.summarize(renderer);
        constructor = constructor == null
                ? VanillaModels.get().rendererConstructor(rendererClass, renderer.args())
                : VanillaModels.get().inlineSuperCall(constructor, CONSTRUCTOR);

        Summary submit = this.method(rendererClass, VanillaModels.SUBMIT);
        Value.InstanceCall submitted = submit == null ? null : submitted(submit);
        Value model = submitted != null ? submitted.args().getFirst() : constructor == null ? null : constructor.assigned(new Value.This(), MODEL);

        Summary getTexture = this.method(rendererClass, VanillaModels.GET_TEXTURE_LOCATION);
        Value texture = getTexture != null ? getTexture.returned() : submitted != null ? submitted.args().get(TEXTURE_ARGUMENT) : null;

        boolean living = this.isLiving(rendererClass);
        List<PoseStep> pose = living ? this.livingPose(rendererClass) : submitted == null ? null : PoseStep.read(before(submit, submitted::equals), _ -> null);
        if (pose != null) {
            Summary fields = constructor;
            pose.replaceAll(step -> step.map(value -> this.resolve(value, rendererClass, fields, 0)));
        }

        Summary created = constructor;
        Summary extract = this.method(rendererClass, VanillaModels.EXTRACT_RENDER_STATE);
        extract = extract == null || created == null ? extract : Values.map(extract, value -> answerNullCheck(value, created));
        return new RendererSummary(rendererClass, constructor, extract, submit,
                this.resolve(model, rendererClass, constructor, 0), this.resolve(texture, rendererClass, constructor, 0),
                submit == null || submitted != null ? null : this.itemScale(submit, extract, rendererClass, constructor),
                living, pose);
    }

    // Renderers can leave some fields empty, such as the model of babies, which decides what is drawn
    @NotNull
    private static Value answerNullCheck(@NotNull Value value, @NotNull Summary constructor) {
        if (!(value instanceof Value.Operation(Value.Operator operator, List<Value> operands))
                || operator != Value.Operator.EQUAL && operator != Value.Operator.NOT_EQUAL
                || !(operands.getFirst() instanceof Value.InstanceField(Value.This renderer, String _, String field)) || !isNull(operands.getLast())) {
            return value;
        }

        Value assigned = constructor.assigned(renderer, field);
        return assigned == null ? value : Value.literal(isNull(assigned) == (operator == Value.Operator.EQUAL));
    }

    private static boolean isNull(@NotNull Value value) {
        return value instanceof Value.Literal(Object literal) && literal == null;
    }

    private boolean isLiving(@NotNull String rendererClass) {
        String vanilla = this.vanillaSuperclass(rendererClass);
        return vanilla != null && VanillaModels.get().isLivingRenderer(vanilla);
    }

    // Living entities are all drawn the same way, except for what their renderers override
    @NotNull
    private List<PoseStep> livingPose(@NotNull String rendererClass) {
        Value bodyRotation = new Value.InstanceField(new Value.Parameter(0), "", "bodyRot");
        Value facing = new Value.Operation(Value.Operator.SUBTRACT, List.of(Value.literal(180), bodyRotation));
        PoseStep turn = PoseStep.rotate(Value.literal(0), facing, Value.literal(0));

        List<PoseStep> steps = new ArrayList<>();
        Summary override = this.vm.summarize(rendererClass, VanillaModels.SUBMIT, null);
        if (override != null) {
            steps.addAll(PoseStep.read(before(override, call -> isSuperCall(call, VanillaModels.SUBMIT)), _ -> null));
        }

        Summary rotations = this.vm.summarize(rendererClass, SETUP_ROTATIONS, null);
        if (rotations == null) {
            steps.add(turn);
        } else {
            rotations = Values.withArguments(rotations, List.of(new Value.Parameter(0), new Value.Parameter(1), bodyRotation, Value.literal(1)));
            steps.addAll(PoseStep.read(rotations.invocations(), call -> isSuperCall(call, SETUP_ROTATIONS) ? turn : null));
        }

        steps.add(PoseStep.scale(-1, -1, 1));
        Summary scale = this.vm.summarize(rendererClass, SCALE, null);
        if (scale != null) {
            steps.addAll(PoseStep.read(scale.invocations(), _ -> null));
        }
        steps.add(PoseStep.translate(0, -1.5, 0));
        return steps;
    }

    // Everything a method does before it makes a call, or nothing if it doesn't make it
    @NotNull
    private static List<Summary.Invocation> before(@NotNull Summary method, @NotNull Predicate<Value> call) {
        for (int i = 0; i < method.invocations().size(); i++) {
            if (call.test(method.invocations().get(i).call())) {
                return method.invocations().subList(0, i);
            }
        }

        return List.of();
    }

    private static boolean isSuperCall(@NotNull Value value, @NotNull String method) {
        return value instanceof Value.InstanceCall(String _, String name, Value.This _, List<Value> _) && name.equals(method);
    }

    // Renderers can draw more than the entity itself, like the patch that keeps water out of a boat, but that comes later
    @Nullable
    private static Value.InstanceCall submitted(@NotNull Summary submit) {
        for (Summary.Invocation invocation : submit.invocations()) {
            if (invocation.call() instanceof Value.InstanceCall call && call.methodName().equals(SUBMIT_MODEL) && call.args().size() > TEXTURE_ARGUMENT) {
                return call;
            }
        }

        return null;
    }

    @Nullable
    private Float itemScale(@NotNull Summary submit, @Nullable Summary extract, @NotNull String rendererClass, @Nullable Summary constructor) {
        // Items lying on the ground are half the size of their texture, which is also the size of a snowball
        boolean ground = extract != null && extract.invocations().stream()
                .anyMatch(invocation -> Values.contains(invocation.call(), value -> value.equals(new Value.Field(ITEM_DISPLAY_CONTEXT, "GROUND"))));
        float scale = ground ? 1 : 2;
        for (Summary.Invocation invocation : submit.invocations()) {
            if (!(invocation.call() instanceof Value.InstanceCall(String owner, String name, Value _, List<Value> args))) {
                continue;
            }

            if (owner.equals(ITEM_RENDER_STATE) && name.equals(VanillaModels.SUBMIT)) {
                return scale;
            } else if (owner.equals(POSE_STACK) && name.equals(SCALE)
                    && this.resolve(args.getFirst(), rendererClass, constructor, 0) instanceof Value.Literal(Float factor)) {
                scale *= factor;
            }
        }

        return null;
    }

    @Nullable
    private Summary method(@NotNull String rendererClass, @NotNull String method) {
        Summary summary = this.vm.summarize(rendererClass, method, null);
        if (summary != null) {
            return VanillaModels.get().inlineSuperCall(summary, method);
        }

        String vanilla = this.vanillaSuperclass(rendererClass);
        return vanilla == null ? null : VanillaModels.get().rendererMethod(vanilla, method);
    }

    @Nullable
    private String vanillaSuperclass(@NotNull String rendererClass) {
        String name = rendererClass.replace('.', '/');
        while (name != null && !VanillaModels.get().isRenderer(name)) {
            try (InputStream in = this.context.classLoader().getResourceAsStream(name + ".class")) {
                name = in == null ? null : ClassFile.of().parse(in.readAllBytes()).superclass().map(ClassEntry::asInternalName).orElse(null);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        return name;
    }

    /**
     * Replaces what a value reads from the renderer with what its constructor put there.
     */
    @Nullable
    private Value resolve(@Nullable Value value, @NotNull String rendererClass, @Nullable Summary constructor, int depth) {
        if (value == null || depth > MAX_DEPTH) {
            return value;
        }

        return Values.map(value, inner -> switch (inner) {
            case Value.InstanceField(Value.This receiver, String _, String field) -> {
                Value assigned = constructor == null ? null : constructor.assigned(receiver, field);
                yield assigned == null ? inner : this.resolve(assigned, rendererClass, constructor, depth + 1);
            }

            case Value.InstanceCall(String _, String name, Value.This _, List<Value> args) when isGetter(args) -> {
                Summary getter = this.vm.summarize(rendererClass, name, null);
                yield getter == null || getter.returned() == null ? inner : this.resolve(getter.returned(), rendererClass, constructor, depth + 1);
            }

            case Value.InstanceField(Value.Constructed receiver, String _, String field) -> this.component(receiver, field, inner);
            case Value.InstanceCall(String owner, String name, Value receiver, List<Value> args) when owner.equals(MODEL_LAYER_LOCATION) && name.equals(MODEL) -> {
                ModelLayerLocation location = Conduits.as(receiver, ModelLayerLocation.class, this.context);
                yield location == null || location.model() == null ? inner : new Value.StaticCall(IDENTIFIER, "fromNamespaceAndPath",
                        List.of(Value.literal(location.model().namespace()), Value.literal(location.model().path())));
            }

            case Value.InstanceCall(String _, String name, Value.Constructed receiver, List<Value> args) when args.isEmpty() -> this.component(receiver, name, inner);
            default -> applyPathFunction(this.vm, inner);
        });
    }

    // Methods such as model() or getTextureLocation(state), which gets the same state as the method it's called from
    private static boolean isGetter(@NotNull List<Value> args) {
        return args.isEmpty() || args.equals(List.of(new Value.Parameter(0)));
    }

    // Records are often used to keep the textures of a variant together
    @NotNull
    private Value component(@NotNull Value.Constructed receiver, @NotNull String name, @NotNull Value read) {
        Summary constructor = this.vm.summarize(receiver);
        Value component = constructor == null ? null : constructor.assigned(new Value.This(), name);
        return component == null ? read : component;
    }

    /**
     * Applies the function given to {@code Identifier.withPath} to the path, as it can't be called later on.
     *
     * @param vm the machine the value was read by
     * @param value the value
     * @return the value, with the path the function returns if it is such a call
     */
    @NotNull
    public static Value applyPathFunction(@NotNull VirtualMachine vm, @NotNull Value value) {
        if (!(value instanceof Value.InstanceCall(String owner, String name, Value receiver, List<Value> args))
                || !name.equals(WITH_PATH) || !(args.getFirst() instanceof Value.Lambda function) || !function.implStatic()) {
            return value;
        }

        List<Value> given = new ArrayList<>(function.captures());
        given.add(new Value.InstanceCall(owner, GET_PATH, receiver, List.of()));
        Summary summary = vm.summarize(function.implOwner(), function.implMethod(), function.implDescriptor());
        return summary == null || summary.returned() == null
                ? value
                : new Value.InstanceCall(owner, name, receiver, List.of(Values.withArguments(summary, given).returned()));
    }
}
