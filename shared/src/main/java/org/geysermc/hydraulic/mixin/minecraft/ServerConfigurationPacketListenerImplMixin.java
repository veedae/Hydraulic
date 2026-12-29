package org.geysermc.hydraulic.mixin.minecraft;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.hydraulic.network.BedrockBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;
import java.util.function.Function;

@Mixin(ServerConfigurationPacketListenerImpl.class)
public abstract class ServerConfigurationPacketListenerImplMixin {
    @Unique
    private static final String VANILLA_PACKAGE = "net.minecraft.";

    @Shadow
    protected abstract void finishCurrentTask(ConfigurationTask.Type type);

    /**
     * Skips what mods do while a Bedrock player joins, such as sending their config. They wait for their client to answer,
     * which Bedrock players don't have, so those would never finish joining.
     */
    @WrapOperation(
            method = "startNextTask",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ConfigurationTask;start(Ljava/util/function/Consumer;)V")
    )
    private void hydraulic$skipModTasks(ConfigurationTask task, Consumer<Packet<?>> sender, Operation<Void> original) {
        if (!task.getClass().getName().startsWith(VANILLA_PACKAGE) && this.hydraulic$isBedrock()) {
            this.finishCurrentTask(task.type());
        } else {
            original.call(task, sender);
        }
    }

    @ModifyExpressionValue(
            method = "handleConfigurationFinished",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/RegistryFriendlyByteBuf;decorator")
    )
    private Function<ByteBuf, RegistryFriendlyByteBuf> hydraulic$markBuffers(Function<ByteBuf, RegistryFriendlyByteBuf> decorator) {
        if (!this.hydraulic$isBedrock()) {
            return decorator;
        }

        return decorator.andThen(buffer -> {
            ((BedrockBuffer) buffer).hydraulic$markBedrock();
            return buffer;
        });
    }

    @Unique
    private boolean hydraulic$isBedrock() {
        return GeyserApi.api().isBedrockPlayer(((ServerConfigurationPacketListenerImpl) (Object) this).getOwner().id());
    }
}
