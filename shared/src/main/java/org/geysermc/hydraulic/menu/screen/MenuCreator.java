package org.geysermc.hydraulic.menu.screen;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.geysermc.hydraulic.menu.MenuIds;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Creates the menus of mods without anyone opening them, to see what is in them.
 */
final class MenuCreator {
    private static final GameProfile PLAYER = new GameProfile(UUID.nameUUIDFromBytes("Hydraulic".getBytes()), "Hydraulic");

    private final ServerLevel level;
    private final ServerPlayer player;
    /** Outside the world, so that blocks which change when they are opened don't end up in it. */
    private final BlockPos pos;

    MenuCreator(@NotNull MinecraftServer server) {
        this.level = server.overworld();
        this.player = new ServerPlayer(server, this.level, PLAYER, ClientInformation.createDefault());
        this.pos = new BlockPos(0, this.level.getMinY() - 1, 0);
    }

    /**
     * Creates the menus of a mod. Those that need more than a block to be opened from are left out.
     *
     * @param namespace the namespace of the mod
     * @return the menus by their ID
     */
    @NotNull
    Map<Identifier, AbstractContainerMenu> create(@NotNull String namespace) {
        Map<Identifier, AbstractContainerMenu> menus = new HashMap<>();
        for (MenuType<?> type : BuiltInRegistries.MENU) {
            if (BuiltInRegistries.MENU.getKey(type).getNamespace().equals(namespace)) {
                add(menus, namespace, () -> type.create(0, this.player.getInventory()));
            }
        }
        for (Block block : BuiltInRegistries.BLOCK) {
            if (BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(namespace)) {
                add(menus, namespace, () -> this.open(block));
            }
        }
        return menus;
    }

    private static void add(@NotNull Map<Identifier, AbstractContainerMenu> menus, @NotNull String namespace, @NotNull Supplier<AbstractContainerMenu> creator) {
        try {
            AbstractContainerMenu menu = creator.get();
            Identifier id = menu == null ? null : MenuIds.of(menu);
            if (id != null && id.getNamespace().equals(namespace)) {
                menus.putIfAbsent(id, menu);
            }
        } catch (RuntimeException | LinkageError ignored) {
            // It needs something that isn't there, such as the block being in the world
        }
    }

    @Nullable
    private AbstractContainerMenu open(@NotNull Block block) {
        BlockState state = block.defaultBlockState();
        BlockEntity blockEntity = block instanceof EntityBlock entityBlock ? entityBlock.newBlockEntity(this.pos, state) : null;
        if (blockEntity != null) {
            blockEntity.setLevel(this.level);
        }

        MenuProvider provider = blockEntity instanceof MenuProvider menuProvider ? menuProvider : state.getMenuProvider(this.level, this.pos);
        return provider == null ? null : provider.createMenu(0, this.player.getInventory(), this.player);
    }
}
