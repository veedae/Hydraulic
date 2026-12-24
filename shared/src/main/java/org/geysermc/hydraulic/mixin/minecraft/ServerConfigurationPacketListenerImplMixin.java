package org.geysermc.hydraulic.mixin.minecraft;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.logging.LogUtils;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.geyser.network.java.LocalChannelWrapper;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Queue;

/**
 * Lets Bedrock players join when mods check if the client has them. Geyser can't answer them, and players get the content
 * of the mods from Hydraulic.
 */
@Mixin(ServerConfigurationPacketListenerImpl.class)
public abstract class ServerConfigurationPacketListenerImplMixin extends ServerCommonPacketListenerImpl {
    @Unique
    private static final Logger HYDRAULIC$LOGGER = LogUtils.getLogger();

    @Unique
    private boolean hydraulic$starting;

    private ServerConfigurationPacketListenerImplMixin(MinecraftServer server, Connection connection, CommonListenerCookie cookie) {
        super(server, connection, cookie);
    }

    /**
     * Fabric API has its own step for the tasks that come before the configuration of the game
     */
    @WrapOperation(
            method = {"startNextTask", "pollEarlyTasks"},
            at = @At(value = "INVOKE", target = "Ljava/util/Queue;poll()Ljava/lang/Object;")
    )
    private Object hydraulic$skipModdedTasks(Queue<ConfigurationTask> tasks, Operation<Object> original) {
        if (this.hydraulic$isBedrock()) {
            tasks.removeIf(task -> !task.getClass().getName().startsWith("net.minecraft."));
        }
        return original.call(tasks);
    }

    @WrapMethod(method = "startConfiguration")
    private void hydraulic$startConfiguration(Operation<Void> original) {
        this.hydraulic$starting = true;
        original.call();
        this.hydraulic$starting = false;
    }

    /**
     * The game itself never disconnects a player before their configuration has started
     */
    @Override
    public void disconnect(@NotNull DisconnectionDetails details) {
        if (this.hydraulic$starting && this.hydraulic$isBedrock()) {
            HYDRAULIC$LOGGER.info("Letting {} join from Bedrock without a mod: {}", this.getOwner().name(), details.reason().getString());
        } else {
            super.disconnect(details);
        }
    }

    @Unique
    private boolean hydraulic$isBedrock() {
        // Geyser only knows the player after it has handled the login, and the server can be here before that
        return ((ConnectionAccessor) this.connection).hydraulic$channel() instanceof LocalChannelWrapper
                || GeyserApi.api().isBedrockPlayer(this.getOwner().id());
    }
}
