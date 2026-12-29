package org.geysermc.hydraulic.mixin.minecraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.hydraulic.menu.BedrockMenu;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.OptionalInt;

/**
 * Shows the menus of mods to Bedrock players.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Unique
    @Nullable
    private MenuProvider hydraulic$menuProvider;

    // NeoForge has another method with more parameters
    @Inject(method = "openMenu*", at = @At("HEAD"))
    private void hydraulic$rememberProvider(CallbackInfoReturnable<OptionalInt> cir, @Local(argsOnly = true) @Nullable MenuProvider provider) {
        this.hydraulic$menuProvider = provider;
    }

    @WrapOperation(
            method = "initMenu",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;setSynchronizer(Lnet/minecraft/world/inventory/ContainerSynchronizer;)V")
    )
    private void hydraulic$showMenu(AbstractContainerMenu menu, ContainerSynchronizer synchronizer, Operation<Void> original) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (!BedrockMenu.isModded(((AbstractContainerMenuAccessor) menu).hydraulic$menuType()) || !GeyserApi.api().isBedrockPlayer(player.getUUID())) {
            original.call(menu, synchronizer);
            return;
        }

        Component title = this.hydraulic$menuProvider == null ? CommonComponents.EMPTY : this.hydraulic$menuProvider.getDisplayName();
        this.hydraulic$menuProvider = null;
        BedrockMenu shown = BedrockMenu.open(player, menu, title, synchronizer);
        original.call(menu, shown == null ? synchronizer : shown);
        if (shown == null) {
            hydraulic$closeLater(player, menu);
        } else if (((AbstractContainerMenuAccessor) menu).hydraulic$synchronizer() != shown) {
            // Some menus always use their own, which only works with the mod's screen
            ((AbstractContainerMenuAccessor) menu).hydraulic$setSynchronizer(shown);
            menu.sendAllDataToRemote();
        }
    }

    // The player couldn't close a menu they don't see. It is still being opened, so this has to wait
    @Unique
    private static void hydraulic$closeLater(ServerPlayer player, AbstractContainerMenu menu) {
        MinecraftServer server = player.level().getServer();
        server.schedule(server.wrapRunnable(() -> {
            if (player.containerMenu == menu) {
                player.closeContainer();
                player.sendOverlayMessage(Component.literal("This screen can't be shown on Bedrock"));
            }
        }));
    }
}
