package org.geysermc.hydraulic.menu;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.HashedStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetDataPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.hydraulic.HydraulicImpl;
import org.geysermc.hydraulic.api.SettingsMenu;
import org.geysermc.hydraulic.compat.MenuCompat;
import org.geysermc.hydraulic.menu.screen.MenuScreen;
import org.geysermc.hydraulic.menu.screen.MenuScreens;
import org.geysermc.hydraulic.menu.screen.ScreenLayout;
import org.geysermc.hydraulic.mixin.minecraft.AbstractContainerMenuAccessor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.RecordComponent;
import java.util.List;

/**
 * Shows the modded menus a Bedrock player opens as chests, since their game has no screens for them.
 * <p>
 * The server keeps running the real menu. Only the packets are changed: what it sends is moved to where
 * {@link MenuLayout} puts each slot, and the player's clicks are moved back.
 */
public final class MenuTranslator {
    private static final List<MenuType<ChestMenu>> CHESTS = List.of(
            MenuType.GENERIC_9x1, MenuType.GENERIC_9x2, MenuType.GENERIC_9x3,
            MenuType.GENERIC_9x4, MenuType.GENERIC_9x5, MenuType.GENERIC_9x6
    );

    private final ServerPlayer player;

    // The title of the menu being opened, until the server gets to the menu itself
    private Component title = Component.empty();

    private AbstractContainerMenu menu;
    private MenuCompat compat;
    private MenuLayout layout;
    private int page;
    private int[] values;
    private ClientboundOpenScreenPacket openPacket;
    private boolean showsSettings;

    // The translated packet being passed on, which shouldn't be translated again
    private Packet<?> forwarded;

    public MenuTranslator(@NotNull ServerPlayer player) {
        this.player = player;
    }

    /**
     * Gets the title of the modded menu a packet opens.
     *
     * @param packet the packet
     * @return the title, or {@code null} if the packet doesn't open a modded menu
     */
    @Nullable
    public static Component moddedTitle(@NotNull Packet<?> packet) {
        return switch (packet) {
            case ClientboundOpenScreenPacket open when isModded(BuiltInRegistries.MENU.getKey(open.getType())) -> open.getTitle();
            case ClientboundCustomPayloadPacket custom -> HydraulicImpl.instance().menuTitle(custom.payload());
            case Record added when isModded(packet.type().id()) -> text(added);
            default -> null;
        };
    }

    /**
     * Gets the text in a packet that a mod added. If it opens a menu, that is the title.
     */
    @Nullable
    private static Component text(@NotNull Record packet) {
        try {
            for (RecordComponent component : packet.getClass().getRecordComponents()) {
                if (component.getType() == Component.class) {
                    return (Component) component.getAccessor().invoke(packet);
                }
            }
        } catch (ReflectiveOperationException e) {
            return null;
        }
        return null;
    }

    private static boolean isModded(@Nullable Identifier type) {
        return type != null && !type.getNamespace().equals(Identifier.DEFAULT_NAMESPACE);
    }

    /**
     * Remembers the title of the menu the server is about to open.
     *
     * @param title the title
     */
    public void opening(@NotNull Component title) {
        // Mods don't translate a title that their screen never shows
        this.title = isTranslated(title) ? title : Component.empty();
    }

    private static boolean isTranslated(@NotNull Component title) {
        return !(title.getContents() instanceof TranslatableContents text)
                || text.getFallback() != null
                || Language.getInstance().has(text.getKey());
    }

    /**
     * Opens a menu for the player, if it is one their game has no screen for.
     *
     * @param menu the menu the server opened
     */
    public void opened(@NotNull AbstractContainerMenu menu) {
        Identifier id = MenuIds.of(menu);
        if (id == null || !GeyserApi.api().isBedrockPlayer(this.player.getUUID())) {
            return;
        }

        if (MenuForm.show(this.player, menu, this.title)) {
            this.title = Component.empty();
            return;
        }

        MenuType<?> type = vanillaType(menu);
        if (type == null) {
            this.menu = menu;
            this.compat = HydraulicImpl.instance().compat().menu(id);
            this.layout = this.layout(menu, id);
            this.page = 0;
            this.showsSettings = false;
            this.values = new int[((AbstractContainerMenuAccessor) menu).hydraulic$dataSlots().size()];
            type = CHESTS.get(this.layout.rows() - 1);
        }

        this.openPacket = new ClientboundOpenScreenPacket(menu.containerId, type, this.title);
        this.player.connection.send(this.openPacket);
        this.title = Component.empty();
    }

    /**
     * Creates the layout for a menu, choosing the Bedrock screen that looks like its Java one if there is one.
     */
    @NotNull
    private MenuLayout layout(@NotNull AbstractContainerMenu menu, @NotNull Identifier id) {
        List<MenuLayout.SlotInfo> slots = MenuLayout.slots(menu);
        List<MenuCell> extras = MenuLayout.extras(menu, this.compat);
        if (menu instanceof SettingsMenu settingsMenu && !settingsMenu.settings(this.player).isEmpty()) {
            extras.addFirst(new MenuCell.Settings());
        }
        if (MenuScreens.isUnknown(id)) {
            HydraulicImpl.instance().compat().learnScreen(id, ScreenLayout.of(menu));
        }

        MenuScreen screen = MenuScreens.get(id);
        MenuLayout layout = screen == null ? null : MenuLayout.onScreen(screen.layout(), slots, extras);
        if (layout != null) {
            this.title = screen.mark(this.title);
            return layout;
        }
        return MenuLayout.create(slots, extras);
    }

    /**
     * Gets the vanilla menu a modded one has the same slots as, which has a better screen than a chest.
     */
    @Nullable
    private static MenuType<?> vanillaType(@NotNull AbstractContainerMenu menu) {
        // Set by the constructor of the vanilla menu that the modded one extends
        MenuType<?> extended = ((AbstractContainerMenuAccessor) menu).hydraulic$menuType();
        if (extended != null && !isModded(BuiltInRegistries.MENU.getKey(extended))) {
            return extended;
        }
        return menu instanceof AbstractFurnaceMenu && menu.slots.size() == AbstractFurnaceMenu.SLOT_COUNT + 36 ? MenuType.FURNACE : null;
    }

    /**
     * Forgets the open menu.
     */
    public void closed() {
        this.menu = null;
    }

    /**
     * Sends a packet about the open menu in the form the player's chest needs.
     *
     * @param packet the packet the server is sending
     * @return whether the packet was handled, so the original shouldn't be sent
     */
    public boolean send(@NotNull Packet<?> packet) {
        if (this.menu == null || packet == this.forwarded) {
            return false;
        }

        switch (packet) {
            case ClientboundContainerSetContentPacket content when content.containerId() == this.menu.containerId -> {
                List<ItemStack> items = this.cells().stream().map(cell -> this.item(cell, content.items())).toList();
                this.forward(new ClientboundContainerSetContentPacket(content.containerId(), content.stateId(), items, content.carriedItem()));
            }
            case ClientboundContainerSetSlotPacket slot when slot.getContainerId() == this.menu.containerId ->
                    this.sendCell(new MenuCell.Slot(slot.getSlot()), slot.getStateId(), slot.getItem());
            case ClientboundContainerSetDataPacket data when data.getContainerId() == this.menu.containerId -> {
                this.values[data.getId()] = data.getValue();
                this.sendCell(MenuCell.Display.INFO, this.menu.getStateId(), MenuItems.info(this.values, this.compat.info()));
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void sendCell(@NotNull MenuCell cell, int stateId, @NotNull ItemStack item) {
        int index = this.cells().indexOf(cell);
        if (index != -1) {
            this.forward(new ClientboundContainerSetSlotPacket(this.menu.containerId, stateId, index, item));
        }
    }

    private void forward(@NotNull Packet<?> packet) {
        this.forwarded = packet;
        this.player.connection.send(packet);
    }

    @NotNull
    private ItemStack item(@NotNull MenuCell cell, @NotNull List<ItemStack> menuItems) {
        return switch (cell) {
            case MenuCell.Slot(int index) -> menuItems.get(index);
            case MenuCell.InventorySlot(int slot) -> this.player.getInventory().getItem(slot);
            case MenuCell.Button(MenuCompat.Button button) -> MenuItems.button(button);
            case MenuCell.Settings ignored -> MenuItems.settings();
            case MenuCell.TurnPage(int page) -> MenuItems.turnPage(page);
            case MenuCell.Display.INFO -> MenuItems.info(this.values, this.compat.info());
            case MenuCell.Display.FILLER -> MenuItems.filler();
            case MenuCell.Display.EMPTY -> ItemStack.EMPTY;
        };
    }

    /**
     * Handles a click in the player's chest.
     *
     * @param packet the click
     * @return whether the click was handled, so the server shouldn't handle the original
     */
    public boolean click(@NotNull ServerboundContainerClickPacket packet) {
        if (this.menu == null || packet == this.forwarded || packet.containerId() != this.menu.containerId) {
            return false;
        }

        // Clicks outside the chest have a negative slot and mean the same in every menu
        MenuCell cell = packet.slotNum() < 0 ? new MenuCell.Slot(packet.slotNum()) : this.cells().get(packet.slotNum());
        switch (cell) {
            case MenuCell.Slot(int index) -> this.clickSlot(packet, index);
            case MenuCell.Button(MenuCompat.Button button) -> {
                this.player.connection.handleContainerButtonClick(new ServerboundContainerButtonClickPacket(packet.containerId(), button.id()));
                this.refresh();
            }
            case MenuCell.Settings ignored -> {
                this.showsSettings = true;
                MenuForm.showSettings(this.player, this.menu, Component.literal("Settings"), (SettingsMenu) this.menu, this::closedSettings);
            }
            case MenuCell.TurnPage(int page) -> {
                this.page = page;
                this.refresh();
            }
            case MenuCell.InventorySlot ignored -> this.refresh();
            case MenuCell.Display ignored -> this.refresh();
        }
        return true;
    }

    /**
     * Handles the player's chest being closed.
     *
     * @return whether the menu stays open, because the chest only made place for the form with its settings
     */
    public boolean close() {
        return this.menu != null && this.showsSettings;
    }

    private void closedSettings() {
        this.showsSettings = false;
        this.forward(this.openPacket);
        this.refresh();
    }

    private void clickSlot(@NotNull ServerboundContainerClickPacket packet, int index) {
        Int2ObjectMap<HashedStack> changedSlots = new Int2ObjectOpenHashMap<>();
        packet.changedSlots().forEach((changed, item) -> {
            if (this.cells().get(changed) instanceof MenuCell.Slot(int changedIndex)) {
                changedSlots.put(changedIndex, item);
            }
        });

        ServerboundContainerClickPacket translated = new ServerboundContainerClickPacket(
                packet.containerId(), packet.stateId(), (short) index, packet.buttonNum(),
                packet.containerInput(), changedSlots, packet.carriedItem()
        );
        this.forwarded = translated;
        this.player.connection.handleContainerClick(translated);
    }

    /**
     * Sends everything again, undoing what the player's game thought a click did.
     */
    private void refresh() {
        if (this.menu != null) {
            this.menu.sendAllDataToRemote();
        }
    }

    @NotNull
    private List<MenuCell> cells() {
        return this.layout.pages().get(this.page);
    }
}
