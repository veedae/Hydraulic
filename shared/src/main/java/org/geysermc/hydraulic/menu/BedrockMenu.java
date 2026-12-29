package org.geysermc.hydraulic.menu;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.HashedStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.RemoteSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Shows the menu of a mod to a Bedrock player, who doesn't have its screen. They see its slots in a chest instead, and
 * what they do there happens in the actual menu.
 */
public final class BedrockMenu implements ContainerSynchronizer {
    private static final List<MenuType<?>> CHESTS = List.of(MenuType.GENERIC_9x1, MenuType.GENERIC_9x2, MenuType.GENERIC_9x3,
            MenuType.GENERIC_9x4, MenuType.GENERIC_9x5, MenuType.GENERIC_9x6);

    private final ServerPlayer player;
    private final AbstractContainerMenu menu;
    private final ContainerSynchronizer synchronizer;
    private final MenuLayout layout;
    private int page;

    private BedrockMenu(@NotNull ServerPlayer player, @NotNull AbstractContainerMenu menu, @NotNull ContainerSynchronizer synchronizer, @NotNull MenuLayout layout) {
        this.player = player;
        this.menu = menu;
        this.synchronizer = synchronizer;
        this.layout = layout;
    }

    /**
     * Checks whether a type of menu is from a mod, which means Geyser can't show it.
     *
     * @param type the type, or null if the menu doesn't have one
     * @return whether it is
     */
    public static boolean isModded(@Nullable MenuType<?> type) {
        Identifier id = type == null ? null : BuiltInRegistries.MENU.getKey(type);
        return id != null && !id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE);
    }

    /**
     * Opens a chest that shows a menu.
     *
     * @param player the player to show it to
     * @param menu the menu
     * @param title the title of the menu
     * @param synchronizer what would send the menu's contents to a Java player
     * @return what sends the menu's contents to the player, or null if there is nothing a chest can show
     */
    @Nullable
    public static BedrockMenu open(@NotNull ServerPlayer player, @NotNull AbstractContainerMenu menu, @NotNull Component title,
                                   @NotNull ContainerSynchronizer synchronizer) {
        MenuLayout layout = MenuLayout.of(menu.slots);
        if (layout == null) {
            return null;
        }

        player.connection.send(new ClientboundOpenScreenPacket(menu.containerId, CHESTS.get(layout.rows() - 1), title));
        return new BedrockMenu(player, menu, synchronizer, layout);
    }

    /**
     * Changes what a player did in the chest to what that does in the menu.
     *
     * @param click the click in the chest
     * @return the click in the menu, or null if nothing happens in it
     */
    @Nullable
    public ServerboundContainerClickPacket translate(@NotNull ServerboundContainerClickPacket click) {
        // Clicks outside the chest have a negative slot
        int slot = click.slotNum() < 0 ? click.slotNum() : this.slot(click.slotNum());
        if (click.slotNum() >= 0 && slot < 0) {
            if (slot == MenuLayout.PREVIOUS_PAGE) {
                this.page--;
            } else if (slot == MenuLayout.NEXT_PAGE) {
                this.page++;
            }
            // Bedrock already moved the item
            this.menu.sendAllDataToRemote();
            return null;
        }

        Int2ObjectMap<HashedStack> changed = new Int2ObjectOpenHashMap<>();
        click.changedSlots().forEach((shown, stack) -> {
            int changedSlot = this.slot(shown);
            if (changedSlot >= 0) {
                changed.put(changedSlot, stack);
            }
        });
        return new ServerboundContainerClickPacket(click.containerId(), click.stateId(), (short) slot, click.buttonNum(),
                click.containerInput(), changed, click.carriedItem());
    }

    @Override
    public void sendInitialData(@NotNull AbstractContainerMenu container, @NotNull List<ItemStack> items, @NotNull ItemStack carried, int @NotNull [] data) {
        List<ItemStack> shown = new ArrayList<>();
        for (int slot : Arrays.copyOf(this.layout.pages().get(this.page), this.layout.rows() * MenuLayout.COLUMNS)) {
            shown.add(switch (slot) {
                case MenuLayout.NOTHING -> named(Items.STAINED_GLASS_PANE.gray(), "");
                case MenuLayout.PREVIOUS_PAGE -> named(Items.ARROW, "Previous page");
                case MenuLayout.NEXT_PAGE -> named(Items.ARROW, "Next page");
                default -> slot < items.size() ? items.get(slot) : ItemStack.EMPTY;
            });
        }

        // Always shown along with a chest, while menus don't have to include it
        List<ItemStack> inventory = this.player.getInventory().getNonEquipmentItems().stream().map(ItemStack::copy).toList();
        shown.addAll(inventory.subList(Inventory.SELECTION_SIZE, inventory.size()));
        shown.addAll(inventory.subList(0, Inventory.SELECTION_SIZE));

        this.player.connection.send(new ClientboundContainerSetContentPacket(container.containerId, container.incrementStateId(), shown, carried));
    }

    @Override
    public void sendSlotChange(@NotNull AbstractContainerMenu container, int slot, @NotNull ItemStack stack) {
        int[] slots = this.layout.pages().get(this.page);
        for (int shown = 0; shown < slots.length; shown++) {
            if (slots[shown] == slot) {
                this.player.connection.send(new ClientboundContainerSetSlotPacket(container.containerId, container.incrementStateId(), shown, stack));
            }
        }
    }

    @Override
    public void sendCarriedChange(@NotNull AbstractContainerMenu container, @NotNull ItemStack stack) {
        this.synchronizer.sendCarriedChange(container, stack);
    }

    @Override
    public void sendDataChange(@NotNull AbstractContainerMenu container, int id, int value) {
        // Only the mod's screen knows what this means
    }

    @Override
    @NotNull
    public RemoteSlot createSlot() {
        return this.synchronizer.createSlot();
    }

    private int slot(int shown) {
        int[] slots = this.layout.pages().get(this.page);
        return shown < slots.length ? slots[shown] : MenuLayout.NOTHING;
    }

    private static ItemStack named(@NotNull Item item, @NotNull String name) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }
}
