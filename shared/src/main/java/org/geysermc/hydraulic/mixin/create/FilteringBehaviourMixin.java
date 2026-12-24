package org.geysermc.hydraulic.mixin.create;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import org.geysermc.hydraulic.api.BlockSetting;
import org.geysermc.hydraulic.api.BlockSettings;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.ArrayList;
import java.util.List;

/**
 * The item that a machine is filtered to. Java players set it by clicking on it with the item.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour",
        "com.zurrtum.create.foundation.blockEntity.behaviour.filtering.ServerFilteringBehaviour"
}, remap = false)
public abstract class FilteringBehaviourMixin implements BlockSettings {
    @Shadow
    public abstract ItemStack getFilter(Direction side);

    @Shadow
    public abstract void onShortInteract(Player player, InteractionHand hand, Direction side, BlockHitResult hitResult);

    @Override
    @NotNull
    public List<BlockSetting> blockSettings(@NotNull ServerPlayer player, @NotNull BlockHitResult hit) {
        Inventory inventory = player.getInventory();
        List<Integer> slots = new ArrayList<>();
        List<Component> items = new ArrayList<>();

        ItemStack filter = this.getFilter(hit.getDirection());
        slots.add(inventory.getSelectedSlot());
        items.add(filter.isEmpty() ? Component.literal("Any item") : filter.getHoverName());
        if (!filter.isEmpty()) {
            slots.add(inventory.getSelectedSlot());
            items.add(Component.literal("Any item"));
        }
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (!inventory.getItem(slot).isEmpty()) {
                slots.add(slot);
                items.add(inventory.getItem(slot).getHoverName());
            }
        }
        return List.of(BlockSetting.choice(Component.literal("Filter"), items, 0, item -> this.hydraulic$useItem(player, slots.get(item), hit)));
    }

    @Unique
    private void hydraulic$useItem(ServerPlayer player, int slot, BlockHitResult hit) {
        hydraulic$swapWithHand(player, slot);
        this.onShortInteract(player, InteractionHand.MAIN_HAND, hit.getDirection(), hit);
        hydraulic$swapWithHand(player, slot);
    }

    @Unique
    private static void hydraulic$swapWithHand(ServerPlayer player, int slot) {
        ItemStack held = player.getMainHandItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, player.getInventory().getItem(slot));
        player.getInventory().setItem(slot, held);
    }
}
