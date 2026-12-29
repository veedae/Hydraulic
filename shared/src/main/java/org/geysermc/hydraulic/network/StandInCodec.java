package org.geysermc.hydraulic.network;

import net.minecraft.core.IdMap;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.function.Function;

/**
 * Writes the id of something vanilla has in place of what a mod registers, to buffers Geyser reads.
 *
 * @param codec the codec for everything else
 * @param registryKey the registry
 * @param idMap gets the ids of the registry
 * @param standIn what to write the id of
 * @param <T> what is registered
 * @param <R> what is written, either the registered object or its holder
 */
public record StandInCodec<T, R>(
        @NotNull StreamCodec<RegistryFriendlyByteBuf, R> codec,
        @NotNull ResourceKey<? extends Registry<T>> registryKey,
        @NotNull Function<Registry<T>, IdMap<R>> idMap,
        @NotNull Identifier standIn
) implements StreamCodec<RegistryFriendlyByteBuf, R> {
    private static final Map<ResourceKey<? extends Registry<?>>, Identifier> STAND_INS = Map.of(
            // Geyser ignores the data, as the block at its position isn't a furnace
            Registries.BLOCK_ENTITY_TYPE, Identifier.withDefaultNamespace("furnace"),
            // Bedrock doesn't have luck, so Geyser doesn't show it
            Registries.MOB_EFFECT, Identifier.withDefaultNamespace("luck")
    );

    /**
     * Uses a stand-in for what mods register, if the registry has one.
     *
     * @param codec the codec of the registry
     * @param registryKey the registry
     * @param idMap gets the ids of the registry
     * @param <T> what is registered
     * @param <R> what is written
     * @return the codec to use
     */
    @NotNull
    public static <T, R> StreamCodec<RegistryFriendlyByteBuf, R> wrap(
            @NotNull StreamCodec<RegistryFriendlyByteBuf, R> codec,
            @NotNull ResourceKey<? extends Registry<T>> registryKey,
            @NotNull Function<Registry<T>, IdMap<R>> idMap
    ) {
        Identifier standIn = STAND_INS.get(registryKey);
        return standIn == null ? codec : new StandInCodec<>(codec, registryKey, idMap, standIn);
    }

    @Override
    public R decode(RegistryFriendlyByteBuf buffer) {
        return this.codec.decode(buffer);
    }

    @Override
    public void encode(RegistryFriendlyByteBuf buffer, R value) {
        if (BedrockBuffer.isBedrock(buffer)) {
            Registry<T> registry = buffer.registryAccess().lookupOrThrow(this.registryKey);
            T registered = registry.byId(this.idMap.apply(registry).getId(value));
            Identifier id = registered == null ? null : registry.getKey(registered);
            if (id != null && !id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE)) {
                VarInt.write(buffer, registry.getId(registry.getValue(this.standIn)));
                return;
            }
        }

        this.codec.encode(buffer, value);
    }
}
