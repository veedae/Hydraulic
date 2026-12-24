package org.geysermc.hydraulic.fabric.test;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import org.geysermc.hydraulic.fabric.test.menu.MachineMenu;
import org.geysermc.hydraulic.fabric.test.menu.StorageMenu;

/**
 * Menus without a vanilla equivalent, opened with {@code /hydraulictest <menu>}.
 */
public class ModMenus {
    public static final MenuType<MachineMenu> MACHINE = register("machine", new MenuType<>(MachineMenu::new, FeatureFlags.VANILLA_SET));
    public static final MenuType<StorageMenu> STORAGE = register("storage", new ExtendedMenuType<>(StorageMenu::new, ByteBufCodecs.VAR_INT));

    private static final MenuProvider MACHINE_PROVIDER = new SimpleMenuProvider((id, inventory, player) -> new MachineMenu(id, inventory), Component.translatable("container.hydraulic_test_mod.machine"));
    private static final MenuProvider STORAGE_PROVIDER = new ExtendedMenuProvider<Integer>() {
        @Override
        public Integer getScreenOpeningData(ServerPlayer player) {
            return 0;
        }

        @Override
        public Component getDisplayName() {
            return Component.literal("Storage");
        }

        @Override
        public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
            return new StorageMenu(containerId, inventory, 0);
        }
    };

    private static <T extends AbstractContainerMenu> MenuType<T> register(String name, MenuType<T> type) {
        return Registry.register(BuiltInRegistries.MENU, Identifier.fromNamespaceAndPath(HydraulicTestMod.MOD_ID, name), type);
    }

    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(OpenMachinePayload.TYPE, OpenMachinePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(OpenMachinePayload.TYPE, (payload, context) -> open(context.player(), MACHINE_PROVIDER));

        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(Commands.literal("hydraulictest")
                .then(Commands.literal("machine").executes(command -> open(command.getSource().getPlayerOrException(), MACHINE_PROVIDER)))
                .then(Commands.literal("storage").executes(command -> open(command.getSource().getPlayerOrException(), STORAGE_PROVIDER)))));
    }

    /**
     * What a client would send when the key for the machine is pressed.
     */
    private record OpenMachinePayload() implements CustomPacketPayload {
        private static final Type<OpenMachinePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(HydraulicTestMod.MOD_ID, "open_machine"));
        private static final StreamCodec<ByteBuf, OpenMachinePayload> CODEC = StreamCodec.unit(new OpenMachinePayload());

        @Override
        public Type<OpenMachinePayload> type() {
            return TYPE;
        }
    }

    private static int open(ServerPlayer player, MenuProvider provider) {
        return player.openMenu(provider).orElse(0);
    }
}
