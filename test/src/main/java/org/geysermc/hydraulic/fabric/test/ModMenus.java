package org.geysermc.hydraulic.fabric.test;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.blocks.BlockInput;
import net.minecraft.commands.arguments.blocks.BlockStateArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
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
                .then(Commands.literal("storage").executes(command -> open(command.getSource().getPlayerOrException(), STORAGE_PROVIDER)))
                .then(Commands.literal("block").then(Commands.argument("block", BlockStateArgument.block(context))
                        .executes(command -> use(command.getSource().getPlayerOrException(), BlockStateArgument.getBlock(command, "block")))))));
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

    /**
     * Places a block above the player and uses it, to open the menus of other mods.
     */
    private static int use(ServerPlayer player, BlockInput block) {
        BlockPos ground = player.blockPosition().above(2);
        player.level().setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
        player.level().removeBlock(ground.above(), false);
        useOn(player, ground, new ItemStack(block.getState().getBlock()));

        // Some blocks have to be activated first
        boolean used = useOn(player, ground.above(), ItemStack.EMPTY);
        return used && player.containerMenu == player.inventoryMenu && !useOn(player, ground.above(), ItemStack.EMPTY) ? 0 : 1;
    }

    private static boolean useOn(ServerPlayer player, BlockPos pos, ItemStack item) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        return player.gameMode.useItemOn(player, player.level(), item, InteractionHand.MAIN_HAND, hit).consumesAction();
    }

    private static int open(ServerPlayer player, MenuProvider provider) {
        return player.openMenu(provider).orElse(0);
    }
}
