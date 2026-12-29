package org.geysermc.hydraulic.client;

import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.entity.runtime.ValueEvaluator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Type;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/**
 * Evaluates values with the classes of the client, and makes objects of the lambdas in them.
 */
public final class ClientEvaluator extends ValueEvaluator {
    private final ClassLoader loader;

    /**
     * @param loader the loader that has the classes of the client
     */
    public ClientEvaluator(@NotNull ClassLoader loader) {
        this.loader = loader;
    }

    @Override
    @NotNull
    protected Class<?> type(@NotNull String internalName, @NotNull Object subject) {
        try {
            return Class.forName(internalName.replace('/', '.'), true, this.loader);
        } catch (ClassNotFoundException e) {
            throw new UnsupportedOperationException("Missing class " + internalName, e);
        }
    }

    @Override
    @NotNull
    protected Object lambda(Value.@NotNull Lambda lambda, @NotNull Object subject) {
        Class<?> type = this.type(Type.getReturnType(lambda.descriptor()).getInternalName(), subject);
        return Proxy.newProxyInstance(this.loader, new Class<?>[] {type}, (proxy, method, args) -> {
            if (method.isDefault()) {
                return InvocationHandler.invokeDefault(proxy, method, args);
            }
            return this.call(lambda, args == null ? List.of() : Arrays.stream(args).map(Value::literal).toList(), subject);
        });
    }

    /**
     * Gets what mods register to be made later on, e.g. with a supplier.
     *
     * @param value what was registered, which can also be the object itself
     * @return the object
     * @throws UnsupportedOperationException if it can't be made
     */
    @Nullable
    public Object provided(@NotNull Value value) {
        Object result = value instanceof Value.Lambda lambda ? this.call(lambda, List.of(), this) : this.evaluate(value, this);
        return result instanceof Supplier<?> supplier ? supplier.get() : result;
    }

    /**
     * Gets the method that a lambda of an interface implements.
     *
     * @param type the interface
     * @return the method
     * @throws UnsupportedOperationException if the interface has no such method
     */
    @NotNull
    public static Method functionalMethod(@NotNull Class<?> type) {
        Method method = Arrays.stream(type.getMethods())
                .filter(candidate -> Modifier.isAbstract(candidate.getModifiers()))
                .findFirst()
                .orElseThrow(() -> new UnsupportedOperationException("Not a functional interface: " + type));
        method.setAccessible(true);
        return method;
    }
}
