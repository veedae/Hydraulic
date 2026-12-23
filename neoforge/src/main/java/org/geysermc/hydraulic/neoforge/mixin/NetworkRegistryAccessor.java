package org.geysermc.hydraulic.neoforge.mixin;

import net.minecraft.network.ConnectionProtocol;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/**
 * Exposes which payloads mods accept from their Java clients.
 */
@Mixin(NetworkRegistry.class)
public interface NetworkRegistryAccessor {
    @Accessor("SERVERBOUND_HANDLERS")
    static Map<ConnectionProtocol, Map<Identifier, IPayloadHandler<?>>> hydraulic$serverboundHandlers() {
        throw new AssertionError();
    }
}
