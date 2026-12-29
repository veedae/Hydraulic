package org.geysermc.hydraulic.entity.layer;

import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.entity.layer.geom.LayerDefinition;
import org.geysermc.hydraulic.entity.vanilla.VanillaModels;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Builds the model layers a mod registers by running its code, since they are only described in code.
 */
public final class LayerBuilder {
    private final LayerClassLoader loader;

    /**
     * @param mod the loader that has the mod's files
     */
    public LayerBuilder(@NotNull ClassLoader mod) {
        this.loader = new LayerClassLoader(mod);
    }

    /**
     * Builds a layer.
     *
     * @param definition what the mod registered, which is a method or a lambda, or the definition itself
     * @return the layer
     * @throws ReflectiveOperationException if the code can't be found, or fails
     * @throws LinkageError if the code needs something a server doesn't have
     * @throws UnsupportedOperationException if what was registered can't be run
     */
    @NotNull
    public LayerDefinition build(@NotNull Value definition) throws ReflectiveOperationException {
        if (this.evaluate(definition) instanceof LayerDefinition layer) {
            return layer;
        }
        throw new UnsupportedOperationException("Not a layer definition: " + definition);
    }

    private Object evaluate(Value value) throws ReflectiveOperationException {
        return switch (value) {
            case Value.Literal(Object literal) -> literal;
            case Value.StaticCall(String owner, String method, List<Value> args) -> this.call(owner, method, args);
            case Value.InstanceCall(String owner, String method, Value receiver, List<Value> args) when LayerClassLoader.isGeometry(owner) ->
                    this.invoke(LayerClassLoader.replacement(owner), method, this.evaluate(receiver), this.evaluateAll(args));
            case Value.Lambda lambda when lambda.implOwner() != null && lambda.implStatic() ->
                    this.call(lambda.implOwner(), lambda.implMethod(), lambda.captures());
            // A definition or supplier that was passed on
            case Value.Lambda lambda when lambda.captures().size() == 1 -> this.evaluate(lambda.captures().getFirst());
            default -> throw new UnsupportedOperationException("Can't run " + value);
        };
    }

    private Object[] evaluateAll(List<Value> values) throws ReflectiveOperationException {
        Object[] evaluated = new Object[values.size()];
        for (int i = 0; i < evaluated.length; i++) {
            evaluated[i] = this.evaluate(values.get(i));
        }
        return evaluated;
    }

    private Object call(String owner, String method, List<Value> args) throws ReflectiveOperationException {
        if (VanillaModels.isModelClass(owner)) {
            return VanillaFactories.create(owner, method, LayerDefinition.class, this.evaluateAll(args));
        }
        return this.invoke(LayerClassLoader.replacement(owner), method, null, this.evaluateAll(args));
    }

    private Object invoke(String owner, String name, Object receiver, Object[] args) throws ReflectiveOperationException {
        for (Method method : Class.forName(owner.replace('/', '.'), true, this.loader).getDeclaredMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == args.length) {
                method.setAccessible(true);
                try {
                    return method.invoke(receiver, args);
                } catch (InvocationTargetException e) {
                    throw new UnsupportedOperationException(owner + "." + name + " failed", e.getCause());
                }
            }
        }
        throw new NoSuchMethodException(owner + "." + name);
    }
}
