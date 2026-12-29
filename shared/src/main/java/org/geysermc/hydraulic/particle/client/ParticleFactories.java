package org.geysermc.hydraulic.particle.client;

import net.minecraft.util.RandomSource;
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
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * Makes the providers mods register for their particles, by running the code they are registered with.
 */
public final class ParticleFactories {
    private static final String PROVIDER = (ParticleClassLoader.PARTICLES + "ParticleProvider").replace('/', '.');

    private final ParticleClassLoader loader;
    private final Evaluator evaluator = new Evaluator();

    /**
     * @param vanilla gets the file of one of vanilla's particle classes, or null if there is no such class
     */
    public ParticleFactories(@NotNull Function<String, byte @Nullable []> vanilla) {
        this.loader = new ParticleClassLoader(vanilla);
    }

    /**
     * Makes a provider.
     *
     * @param registered what the mod registered, which is a provider or what makes one from the particle's textures
     * @param textures how many textures the particle has
     * @return the factory using the provider
     * @throws ReflectiveOperationException if the code can't be found
     * @throws LinkageError if the code needs something a server doesn't have
     * @throws UnsupportedOperationException if what was registered can't be run
     */
    @NotNull
    public ParticleFactory create(@NotNull Value registered, int textures) throws ReflectiveOperationException {
        Class<?> providerType = Class.forName(PROVIDER, true, this.loader);
        Object provider = this.evaluator.evaluate(registered, this);
        if (!providerType.isInstance(provider)) {
            Method make = functionalMethod(provider.getClass().getInterfaces()[0]);
            provider = make.invoke(provider, this.sprites(make.getParameterTypes()[0], textures));
        }

        return new ParticleFactory(provider, functionalMethod(providerType));
    }

    // The interface is vanilla's SpriteSet, or one that a platform adds to it
    private Object sprites(@NotNull Class<?> type, int count) {
        List<ParticleSprite> sprites = IntStream.range(0, count).mapToObj(ParticleSprite::new).toList();
        return Proxy.newProxyInstance(this.loader, new Class<?>[] {type}, (_, method, args) -> switch (method.getName()) {
            case "get" -> args[0] instanceof RandomSource random
                    ? sprites.get(random.nextInt(count))
                    : sprites.get((int) args[0] * (count - 1) / (int) args[1]);
            case "first" -> sprites.getFirst();
            case "getSprites" -> sprites;
            default -> null;
        });
    }

    private static Method functionalMethod(@NotNull Class<?> type) {
        Method method = Arrays.stream(type.getMethods())
                .filter(candidate -> Modifier.isAbstract(candidate.getModifiers()))
                .findFirst()
                .orElseThrow(() -> new UnsupportedOperationException("Not a functional interface: " + type));
        method.setAccessible(true);
        return method;
    }

    /**
     * Evaluates values with the classes of the client, and makes objects of the lambdas in them.
     */
    private final class Evaluator extends ValueEvaluator {
        @Override
        @NotNull
        protected Class<?> type(@NotNull String internalName, @NotNull Object subject) {
            try {
                return Class.forName(internalName.replace('/', '.'), true, ParticleFactories.this.loader);
            } catch (ClassNotFoundException e) {
                throw new UnsupportedOperationException("Missing class " + internalName, e);
            }
        }

        @Override
        @NotNull
        protected Object lambda(Value.@NotNull Lambda lambda, @NotNull Object subject) {
            Class<?> type = this.type(Type.getReturnType(lambda.descriptor()).getInternalName(), subject);
            return Proxy.newProxyInstance(ParticleFactories.this.loader, new Class<?>[] {type}, (proxy, method, args) -> {
                if (method.isDefault()) {
                    return InvocationHandler.invokeDefault(proxy, method, args);
                }
                return this.call(lambda, args == null ? List.of() : Arrays.stream(args).map(Value::literal).toList(), subject);
            });
        }
    }
}
