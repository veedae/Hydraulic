package org.geysermc.hydraulic.particle.client;

import net.minecraft.util.RandomSource;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.client.ClientEvaluator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * Makes the providers mods register for their particles, by running the code they are registered with.
 */
public final class ParticleFactories {
    private static final String PROVIDER = (ParticleClassLoader.PARTICLES + "ParticleProvider").replace('/', '.');
    private static final String SPRITES = (ParticleClassLoader.PARTICLES + "SpriteSet").replace('/', '.');

    private final ParticleClassLoader loader;
    private final ClientEvaluator evaluator;

    /**
     * @param vanilla gets the file of one of vanilla's particle classes, or null if there is no such class
     */
    public ParticleFactories(@NotNull Function<String, byte @Nullable []> vanilla) {
        this.loader = new ParticleClassLoader(vanilla);
        this.evaluator = new ClientEvaluator(this.loader);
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
            Method make = ClientEvaluator.functionalMethod(provider.getClass().getInterfaces()[0]);
            provider = make.invoke(provider, this.sprites(make.getParameterTypes()[0], textures));
        }

        return new ParticleFactory(provider, ClientEvaluator.functionalMethod(providerType));
    }

    // The interface is vanilla's SpriteSet, or one that a platform adds to it. Functions of any type take the former
    private Object sprites(@NotNull Class<?> parameter, int count) throws ClassNotFoundException {
        Class<?> type = parameter.isInterface() ? parameter : Class.forName(SPRITES, true, this.loader);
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
}
