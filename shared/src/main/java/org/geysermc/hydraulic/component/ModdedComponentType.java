package org.geysermc.hydraulic.component;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.geysermc.hydraulic.HydraulicImpl;
import org.geysermc.mcprotocollib.protocol.data.game.item.component.DataComponentType;
import org.geysermc.mcprotocollib.protocol.data.game.item.component.DataComponentTypes;
import org.geysermc.mcprotocollib.protocol.data.game.item.component.type.ObjectDataComponent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The type of a component that a mod adds to items. Geyser has no use for these, but it has to read them to get to what
 * comes after them in a packet.
 */
public final class ModdedComponentType extends DataComponentType<Object> {
    private ModdedComponentType(int id, @NotNull net.minecraft.core.component.DataComponentType<?> type) {
        super(id, BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type).toString(), buf -> read(type, buf), (buf, value) -> {
            throw new UnsupportedOperationException("Modded components are never sent by Geyser");
        }, ObjectDataComponent::new);
    }

    @NotNull
    private static Object read(@NotNull net.minecraft.core.component.DataComponentType<?> type, @NotNull ByteBuf buf) {
        return type.streamCodec().decode(new RegistryFriendlyByteBuf(buf, HydraulicImpl.instance().server().registryAccess()));
    }

    /**
     * Gets the type with an id, using the server's own registry.
     *
     * @param id the id in the registry
     * @return the type, or {@code null} if it is one of vanilla's or doesn't exist
     */
    @Nullable
    public static ModdedComponentType of(int id) {
        net.minecraft.core.component.DataComponentType<?> type = id < DataComponentTypes.size() ? null : BuiltInRegistries.DATA_COMPONENT_TYPE.byId(id);
        return type == null ? null : new ModdedComponentType(id, type);
    }
}
