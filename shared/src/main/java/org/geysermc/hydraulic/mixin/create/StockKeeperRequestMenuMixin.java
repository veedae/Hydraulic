package org.geysermc.hydraulic.mixin.create;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.geysermc.hydraulic.api.Setting;
import org.geysermc.hydraulic.api.SettingsMenu;
import org.geysermc.hydraulic.menu.StockMenu;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;

/**
 * Lets players order an item from the stock keeper.
 */
@Pseudo
@Mixin(targets = "com.zurrtum.create.content.logistics.stockTicker.StockKeeperRequestMenu", remap = false)
public abstract class StockKeeperRequestMenuMixin implements SettingsMenu, StockMenu {
    @Unique
    private BlockPos hydraulic$ticker;

    @Unique
    private List<BigItemStackAccessor> hydraulic$stock = List.of();

    @Unique
    private int hydraulic$item;

    @Unique
    private int hydraulic$amount = 1;

    @Unique
    private String hydraulic$address = "";

    @Override
    public void hydraulic$setStock(@NotNull BlockPos ticker, @NotNull List<BigItemStackAccessor> stock) {
        this.hydraulic$ticker = ticker;
        this.hydraulic$stock = List.copyOf(stock);
    }

    @Override
    @NotNull
    public List<Setting> settings(@NotNull ServerPlayer player) {
        BlockEntity ticker = this.hydraulic$ticker == null ? null : player.level().getBlockEntity(this.hydraulic$ticker);
        if (ticker == null || this.hydraulic$stock.isEmpty()) {
            player.sendSystemMessage(Component.translatable("create.gui.stock_keeper.inventories_empty"));
            return List.of();
        }

        List<Component> items = this.hydraulic$stock.stream()
                .<Component>map(entry -> entry.hydraulic$getStack().getHoverName().copy().append(" (" + entry.hydraulic$getCount() + ")"))
                .toList();
        // The stock is sorted by count
        int max = this.hydraulic$stock.getFirst().hydraulic$getCount();
        this.hydraulic$address = ticker.saveCustomOnly(player.registryAccess()).getStringOr("PreviousAddress", "");
        return List.of(
                Setting.choice(Component.literal("Item"), items, this.hydraulic$item, item -> this.hydraulic$item = item),
                Setting.number(Component.literal("Amount"), 1, max, this.hydraulic$amount, amount -> this.hydraulic$amount = amount),
                Setting.text(
                        Component.translatable("create.gui.stock_keeper.package_address"),
                        this.hydraulic$address,
                        address -> this.hydraulic$address = address
                )
        );
    }

    /**
     * Sends the order the way Create's screen does.
     */
    @Override
    public void submit(@NotNull ServerPlayer player) {
        BigItemStackAccessor entry = this.hydraulic$stock.get(this.hydraulic$item);
        RegistryFriendlyByteBuf order = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.registryAccess());
        order.writeBlockPos(this.hydraulic$ticker);
        order.writeVarInt(1);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(order, entry.hydraulic$getStack());
        order.writeVarInt(Math.min(this.hydraulic$amount, entry.hydraulic$getCount()));
        // No recipes to craft
        order.writeVarInt(0);
        order.writeUtf(this.hydraulic$address);
        // The order isn't saved on an item
        order.writeBoolean(false);
        PackageOrderRequestPacketAccessor.hydraulic$getCodec().decode(order).handle(player.connection);
    }
}
