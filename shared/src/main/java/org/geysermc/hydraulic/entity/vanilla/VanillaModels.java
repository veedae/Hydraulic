package org.geysermc.hydraulic.entity.vanilla;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.entity.JavaEntityModel;
import org.geysermc.hydraulic.entity.animation.RenderStateDefaults;
import org.geysermc.hydraulic.entity.animation.Values;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.ClassEntry;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Vanilla's entity model layers, model code and renderer code, read from the client jar when Hydraulic was built,
 * for mods that reuse them. The client jar isn't on a server, so this is the only way to see them.
 */
public final class VanillaModels {
    public static final String RESOURCE = "hydraulic/vanilla-models.json";
    public static final String MODEL_LAYERS = "net/minecraft/client/model/geom/ModelLayers";
    public static final String SUPERCLASS = "superclass";
    public static final String GET_TEXTURE_LOCATION = "getTextureLocation";
    public static final String EXTRACT_RENDER_STATE = "extractRenderState";
    public static final String SUBMIT = "submit";
    private static final String LIVING_RENDERER = "net/minecraft/client/renderer/entity/LivingEntityRenderer";
    private static final String CONSTRUCTOR = "<init>";
    private static final String MODELS = "net/minecraft/client/model/";
    private static final String GEOMETRY = MODELS + "geom/";

    private static final Logger LOGGER = LoggerFactory.getLogger(VanillaModels.class);
    private static final Gson GSON = new Gson();
    private static volatile VanillaModels instance;

    private final JsonObject layers;
    private final JsonObject locations;
    private final JsonObject models;
    private final JsonObject states;
    private final JsonObject renderers;
    private final Map<String, Summary> summaries = new ConcurrentHashMap<>();
    private final Map<String, RenderStateDefaults.StateClass> renderStates = new ConcurrentHashMap<>();

    private VanillaModels(@NotNull JsonObject json) {
        this.layers = json.getAsJsonObject("layers");
        this.locations = json.has("locations") ? json.getAsJsonObject("locations") : new JsonObject();
        this.models = json.getAsJsonObject("models");
        this.states = json.has("states") ? json.getAsJsonObject("states") : new JsonObject();
        this.renderers = json.has("renderers") ? json.getAsJsonObject("renderers") : new JsonObject();
    }

    /**
     * Gets the bundle shipped with Hydraulic.
     *
     * @return the bundle, empty if it is missing
     */
    @NotNull
    public static VanillaModels get() {
        VanillaModels loaded = instance;
        if (loaded == null) {
            synchronized (VanillaModels.class) {
                loaded = instance;
                if (loaded == null) {
                    instance = loaded = load();
                }
            }
        }

        return loaded;
    }

    @NotNull
    private static VanillaModels load() {
        try (InputStream stream = VanillaModels.class.getClassLoader().getResourceAsStream(RESOURCE)) {
            if (stream != null) {
                return new VanillaModels(JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject());
            }
            LOGGER.warn("{} is missing, so mods reusing vanilla entity models won't be converted", RESOURCE);
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Failed to read {}", RESOURCE, e);
        }

        JsonObject empty = new JsonObject();
        empty.add("layers", new JsonObject());
        empty.add("models", new JsonObject());
        return new VanillaModels(empty);
    }

    /**
     * Gets the key a layer factory call is stored under. Only switches are part of it, such as whether a player's
     * arms are slim.
     *
     * @param owner the internal name of the class declaring the factory
     * @param method the factory method
     * @param args the arguments it was called with
     * @return the key
     */
    @NotNull
    public static String layerKey(@NotNull String owner, @NotNull String method, @NotNull List<Value> args) {
        StringJoiner joined = new StringJoiner(", ", owner + "." + method + "(", ")");
        for (Value arg : args) {
            if (arg instanceof Value.Literal(Integer flag)) {
                joined.add(flag.toString());
            }
        }
        return joined.toString();
    }

    /**
     * Checks whether a class is one of the classes vanilla keeps its entity models in, not counting the ones they
     * are built with.
     *
     * @param className the internal name of the class
     * @return whether it is
     */
    public static boolean isModelClass(@NotNull String className) {
        return className.startsWith(MODELS) && !className.startsWith(GEOMETRY);
    }

    /**
     * Finds the vanilla class that a class extends.
     *
     * @param className the name of the class
     * @param loader the class loader to read classes with
     * @param isVanilla checks whether an internal name is one of the vanilla classes to look for
     * @return the internal name of the vanilla class, which can be the class itself, or null if it doesn't extend any
     */
    @Nullable
    public static String superclass(@NotNull String className, @NotNull ClassLoader loader, @NotNull Predicate<String> isVanilla) {
        String name = className.replace('.', '/');
        while (name != null && !isVanilla.test(name)) {
            try (InputStream in = loader.getResourceAsStream(name + ".class")) {
                name = in == null ? null : ClassFile.of().parse(in.readAllBytes()).superclass().map(ClassEntry::asInternalName).orElse(null);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        return name;
    }

    /**
     * Finds the geometry one of vanilla's factories builds.
     *
     * @param owner the internal name of the class declaring the factory
     * @param method the factory method, such as {@code createBodyLayer}
     * @param args the arguments it is called with
     * @return the geometry, or null if it isn't bundled
     */
    @Nullable
    public JavaEntityModel layer(@NotNull String owner, @NotNull String method, @NotNull List<Value> args) {
        JsonElement found = this.layers.get(layerKey(owner, method, args));
        return found == null ? null : GSON.fromJson(found, JavaEntityModel.class);
    }

    /**
     * Finds the geometry vanilla registers for one of its layer locations.
     *
     * @param field the name of the {@code ModelLayers} field holding the location, such as {@code CREEPER}
     * @return the geometry, or null if it isn't bundled
     */
    @Nullable
    public JavaEntityModel location(@NotNull String field) {
        JsonElement found = this.locations.get(field);
        return found == null ? null : GSON.fromJson(found, JavaEntityModel.class);
    }

    /**
     * Finds the geometry vanilla registers for a layer location.
     *
     * @param namespace the namespace of the location's model
     * @param path the path of the location's model
     * @param layer the layer name
     * @return the geometry, or null if it isn't bundled
     */
    @Nullable
    public JavaEntityModel location(@NotNull String namespace, @NotNull String path, @NotNull String layer) {
        for (Map.Entry<String, JsonElement> entry : this.locations.entrySet()) {
            JavaEntityModel model = GSON.fromJson(entry.getValue(), JavaEntityModel.class);
            if (namespace.equals(model.namespace()) && path.equals(model.path()) && layer.equals(model.layer())) {
                return model;
            }
        }

        return null;
    }

    /**
     * Gets a vanilla model's constructor, as summarized from the client jar.
     *
     * @param modelClass the internal name of the model class
     * @return the summary, or null if the class isn't a vanilla model
     */
    @Nullable
    public Summary constructor(@NotNull String modelClass) {
        return this.summary(this.models, modelClass, "constructor");
    }

    /**
     * Gets a vanilla render state class, as read from the client jar.
     *
     * @param stateClass the internal name of the render state class
     * @return the render state class, or null if it isn't a vanilla render state
     */
    @Nullable
    public RenderStateDefaults.StateClass renderState(@NotNull String stateClass) {
        JsonObject state = this.states.getAsJsonObject(stateClass);
        return state == null ? null : this.renderStates.computeIfAbsent(stateClass, _ -> RenderStateDefaults.StateClass.read(state));
    }

    /**
     * Gets a vanilla model's {@code setupAnim}, as summarized from the client jar.
     *
     * @param modelClass the internal name of the model class
     * @return the summary, or null if the class isn't a vanilla model
     */
    @Nullable
    public Summary setupAnim(@NotNull String modelClass) {
        return this.summary(this.models, modelClass, "setupAnim");
    }

    /**
     * Gets the key a renderer's constructor is stored under.
     *
     * @param parameters how many parameters it has
     * @return the key
     */
    @NotNull
    public static String constructorKey(int parameters) {
        return CONSTRUCTOR + "/" + parameters;
    }

    /**
     * Gets a vanilla renderer's constructor, as summarized from the client jar.
     *
     * @param rendererClass the internal name of the renderer class
     * @param args the arguments it is called with
     * @return the summary for those arguments, or null if the class isn't a vanilla renderer
     */
    @Nullable
    public Summary rendererConstructor(@NotNull String rendererClass, @NotNull List<Value> args) {
        Summary summary = this.rendererMethod(rendererClass, constructorKey(args.size()));
        return summary == null ? null : Values.withArguments(summary, args);
    }

    /**
     * Gets a method of a vanilla renderer, as summarized from the client jar.
     *
     * @param rendererClass the internal name of the renderer class
     * @param method the method, such as {@link #SUBMIT}
     * @return the summary, or null if the class isn't a vanilla renderer or doesn't have the method
     */
    @Nullable
    public Summary rendererMethod(@NotNull String rendererClass, @NotNull String method) {
        for (String owner = rendererClass.replace('.', '/'); this.isRenderer(owner); owner = this.renderers.getAsJsonObject(owner).get(SUPERCLASS).getAsString()) {
            Summary summary = this.summary(this.renderers, owner, method);
            if (summary != null) {
                return this.inlineSuperCall(summary, method);
            }
        }

        return null;
    }

    /**
     * Checks whether a class is a renderer of vanilla's.
     *
     * @param rendererClass the internal name of the class
     * @return whether it is
     */
    public boolean isRenderer(@NotNull String rendererClass) {
        return this.renderers.has(rendererClass.replace('.', '/'));
    }

    /**
     * Checks whether a class is a renderer of vanilla's that draws living entities.
     *
     * @param rendererClass the internal name of the class
     * @return whether it is
     */
    public boolean isLivingRenderer(@NotNull String rendererClass) {
        String owner = rendererClass.replace('.', '/');
        while (this.isRenderer(owner) && !owner.equals(LIVING_RENDERER)) {
            owner = this.renderers.getAsJsonObject(owner).get(SUPERCLASS).getAsString();
        }

        return owner.equals(LIVING_RENDERER);
    }

    /**
     * Inlines the call a mod's class makes to the vanilla class it extends, such as {@code super(root)} or
     * {@code super.setupAnim(state)}, which can't be followed without the client jar.
     *
     * @param summary the summary of a method of the mod's model or renderer
     * @param method the name of the method summarized, such as {@code <init>} or {@code setupAnim}
     * @return the summary with the vanilla call replaced by its effects
     */
    @NotNull
    public Summary inlineSuperCall(@NotNull Summary summary, @NotNull String method) {
        for (Summary.Invocation invocation : summary.invocations()) {
            if (invocation.condition() != null
                    || !(invocation.call() instanceof Value.InstanceCall(String owner, String name, Value.This _, List<Value> args))
                    || !name.equals(method)) {
                continue;
            }

            Summary parent = this.isRenderer(owner)
                    ? this.rendererMethod(owner, method.equals(CONSTRUCTOR) ? constructorKey(args.size()) : method)
                    : this.summary(this.models, owner, method.equals(CONSTRUCTOR) ? "constructor" : method);
            if (parent == null) {
                continue;
            }

            parent = Values.withArguments(parent, args);
            Map<String, Value> assigned = new HashMap<>();
            List<Summary.Assignment> assignments = new ArrayList<>(parent.assignments());
            for (Summary.Assignment assignment : parent.assignments()) {
                String key = fieldKey(assignment.target(), assignment.field());
                if (key != null) {
                    assigned.put(key, assignment.value());
                }
            }

            for (Summary.Assignment assignment : summary.assignments()) {
                String key = fieldKey(assignment.target(), assignment.field());
                assignments.removeIf(inherited -> key != null && key.equals(fieldKey(inherited.target(), inherited.field())));
                assignments.add(new Summary.Assignment(assignment.target(), assignment.className(), assignment.field(),
                        Values.map(assignment.value(), read -> readInherited(read, assigned)))
                );
            }

            // A constructor's this(...) call is already folded into its assignments
            List<Summary.Invocation> inherited = parent.invocations().stream()
                    .filter(other -> !(other.call() instanceof Value.InstanceCall(String _, String called, Value.This _, List<Value> _) && called.equals(CONSTRUCTOR)))
                    .toList();

            List<Summary.Invocation> invocations = new ArrayList<>(summary.invocations());
            int call = invocations.indexOf(invocation);
            invocations.remove(call);
            invocations.addAll(call, inherited);
            return new Summary(summary.returned(), assignments, invocations);
        }

        return summary;
    }

    @NotNull
    private static Value readInherited(@NotNull Value value, @NotNull Map<String, Value> assigned) {
        if (!(value instanceof Value.InstanceField(Value receiver, String _, String field))) {
            return value;
        }

        String key = fieldKey(receiver, field);
        return key != null && assigned.containsKey(key) ? assigned.get(key) : value;
    }

    @Nullable
    private static String fieldKey(@Nullable Value target, @NotNull String field) {
        String receiver = switch (target) {
            case Value.This _ -> "this";
            case Value.InstanceField(Value inner, String _, String name) -> fieldKey(inner, name);
            case null, default -> null;
        };

        return receiver == null ? null : receiver + "." + field;
    }

    @Nullable
    private Summary summary(@NotNull JsonObject classes, @NotNull String className, @NotNull String method) {
        String internal = className.replace('.', '/');
        JsonObject methods = classes.getAsJsonObject(internal);
        if (methods == null || !methods.has(method)) {
            return null;
        }

        return this.summaries.computeIfAbsent(internal + "#" + method, _ -> SummaryCodec.read(methods.getAsJsonObject(method)));
    }
}
