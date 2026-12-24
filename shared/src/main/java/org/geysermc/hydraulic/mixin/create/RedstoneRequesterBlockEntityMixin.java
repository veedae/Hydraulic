package org.geysermc.hydraulic.mixin.create;

import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import org.geysermc.hydraulic.api.BlockSettings;
import org.geysermc.hydraulic.api.Setting;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.ArrayList;
import java.util.List;

/**
 * What a redstone requester orders, and where it is sent.
 */
@Pseudo
@Mixin(targets = "com.zurrtum.create.content.logistics.redstoneRequester.RedstoneRequesterBlockEntity", remap = false)
public abstract class RedstoneRequesterBlockEntityMixin implements BlockSettings {
    @Unique
    private static final int MAX_AMOUNT = 256;

    @Shadow
    public boolean allowPartialRequests;
    @Shadow
    public String encodedTargetAdress;

    @Override
    @NotNull
    public List<Setting> blockSettings(@NotNull ServerPlayer player, @NotNull BlockHitResult hit) {
        List<Component> partial = List.of(
                Component.translatable("create.gui.redstone_requester.dont_allow_partial"), Component.translatable("create.gui.redstone_requester.allow_partial")
        );
        List<Setting> settings = new ArrayList<>();
        settings.add(Setting.text(
                Component.translatable("create.gui.redstone_requester.requester_address"),
                this.encodedTargetAdress,
                address -> this.encodedTargetAdress = address
        ));
        settings.add(Setting.choice(
                Component.literal("Missing items"), partial, this.allowPartialRequests ? 1 : 0, value -> this.allowPartialRequests = value == 1
        ));

        RegistryOps<Tag> ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        List<CompoundTag> items = ((BlockEntity) (Object) this).saveCustomOnly(player.registryAccess())
                .getCompoundOrEmpty("EncodedRequest").getCompoundOrEmpty("ordered_stacks").getListOrEmpty("entries")
                .compoundStream().toList();
        List<Integer> amounts = new ArrayList<>(items.stream().map(item -> item.getIntOr("count", 1)).toList());
        for (int i = 0; i < items.size(); i++) {
            int index = i;
            ItemStack item = items.get(i).read("item_stack", ItemStack.OPTIONAL_CODEC, ops).orElse(ItemStack.EMPTY);
            settings.add(Setting.number(item.getHoverName(), 1, MAX_AMOUNT, amounts.get(i), amount -> {
                amounts.set(index, amount);
                this.hydraulic$setAmounts(player, amounts);
            }));
        }
        return settings;
    }

    /**
     * Sets how much of each item is ordered the way Create's screen does.
     */
    @Unique
    private void hydraulic$setAmounts(ServerPlayer player, List<Integer> amounts) {
        RegistryFriendlyByteBuf packet = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.registryAccess());
        packet.writeBlockPos(((BlockEntity) (Object) this).getBlockPos());
        packet.writeUtf(this.encodedTargetAdress);
        packet.writeBoolean(this.allowPartialRequests);
        packet.writeVarInt(amounts.size());
        amounts.forEach(packet::writeInt);
        RedstoneRequesterConfigurationPacketAccessor.hydraulic$getCodec().decode(packet).handle(player.connection);
    }
}
