package org.geysermc.hydraulic.mixin.minecraft;

import io.netty.channel.Channel;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes what a connection runs over, which tells if it comes from Geyser.
 */
@Mixin(Connection.class)
public interface ConnectionAccessor {
    /**
     * Gets the channel of the connection.
     *
     * @return the channel
     */
    @Accessor("channel")
    Channel hydraulic$channel();
}
