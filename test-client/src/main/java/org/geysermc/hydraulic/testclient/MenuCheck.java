package org.geysermc.hydraulic.testclient;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.protocol.bedrock.data.inventory.FullContainerName;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.ItemStackRequest;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.ItemStackRequestSlotData;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.ItemStackRequestAction;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.TakeAction;
import org.cloudburstmc.protocol.bedrock.packet.BlockEntityDataPacket;
import org.cloudburstmc.protocol.bedrock.packet.ContainerClosePacket;
import org.cloudburstmc.protocol.bedrock.packet.ContainerOpenPacket;
import org.cloudburstmc.protocol.bedrock.packet.InventoryContentPacket;
import org.cloudburstmc.protocol.bedrock.packet.ItemStackRequestPacket;
import org.cloudburstmc.protocol.bedrock.packet.ModalFormRequestPacket;
import org.cloudburstmc.protocol.bedrock.packet.ModalFormResponsePacket;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Opens the menus of the test mod as a Bedrock player and uses them.
 */
public final class MenuCheck {
    private static final int CURSOR = 0;
    private static final int SERVER_TICK_MILLIS = 50;

    private final BedrockTestClient client;
    private int nextRequest = -1;

    MenuCheck(BedrockTestClient client) {
        this.client = client;
    }

    public static void main(String[] args) throws InterruptedException {
        try (BedrockTestClient client = new BedrockTestClient("MenuCheck")) {
            client.join(new InetSocketAddress("127.0.0.1", args.length > 0 ? Integer.parseInt(args[0]) : 19132));
            MenuCheck check = new MenuCheck(client);
            check.machine();
            check.storage();
            check.actions();
        }
        System.out.println("All menu checks passed");
    }

    /**
     * Cells of the machine: its slots at 0 to 2 with the output in the middle, then the buttons and the progress.
     */
    private void machine() throws InterruptedException {
        String title = this.openScreen(() -> this.client.runCommand("/hydraulictest machine"));
        expect("machine has a screen and a translated title", title.matches(".*(§[wxyz]){16}§rMachine"));
        List<ItemData> items = this.awaitContent(content -> !content.stream().allMatch(ItemData.AIR::equals));
        expect("machine starts without output", items.get(1).equals(ItemData.AIR));
        expect("machine has its buttons", isNamed(items.get(3), "lime_dye") && isNamed(items.get(4), "barrier"));

        this.take(items, 3);
        items = this.awaitContent(content -> isNamed(content.get(1), "diamond") && lore(content.get(5)).contains("Progress: 50 of 100"));
        expect("start button makes a diamond and progress", true);
        expect("start button stays in place", isNamed(items.get(3), "lime_dye"));

        this.take(items, 4);
        this.awaitContent(content -> content.get(1).equals(ItemData.AIR));
        expect("reset button clears the output", true);
        this.close();
    }

    private void storage() throws InterruptedException {
        List<ItemData> items = this.open("storage");
        expect("storage has a next page", isNamed(items.get(53), "arrow"));
        expect("storage has no previous page yet", !isNamed(items.get(45), "arrow"));

        this.take(items, 53);
        items = this.awaitContent(content -> isNamed(content.get(45), "arrow"));
        expect("storage turns to page 2", isNamed(items.get(53), "arrow"));

        this.take(items, 53);
        items = this.awaitContent(content -> !isNamed(content.get(53), "arrow"));
        expect("storage ends at page 3", isNamed(items.get(45), "arrow"));
        this.close();
    }

    private void actions() throws InterruptedException {
        this.client.forget(ContainerOpenPacket.class);
        this.client.runCommand("/hydraulic actions");
        ModalFormRequestPacket form = this.client.await(ModalFormRequestPacket.class, request -> request.getFormData().contains("Open machine"));
        expect("action list has the test mod's action", true);

        ModalFormResponsePacket response = new ModalFormResponsePacket();
        response.setFormId(form.getFormId());
        response.setFormData(String.valueOf(button(form, "Open machine")));
        response.setCancelReason(Optional.empty());
        this.client.send(response);
        this.client.await(ContainerOpenPacket.class, open -> true);
        expect("action opens the machine", true);
        this.close();
    }

    /**
     * Finds the position of a button in a form, which other mods can add buttons to as well.
     */
    private static int button(ModalFormRequestPacket form, String text) {
        JsonArray buttons = JsonParser.parseString(form.getFormData()).getAsJsonObject().getAsJsonArray("buttons");
        return IntStream.range(0, buttons.size())
                .filter(index -> buttons.get(index).getAsJsonObject().get("text").getAsString().contains(text))
                .findFirst().orElseThrow();
    }

    private List<ItemData> open(String menu) throws InterruptedException {
        this.openScreen(() -> this.client.runCommand("/hydraulictest " + menu));
        // Geyser can show the chest before its contents have arrived
        return this.awaitContent(content -> !content.stream().allMatch(ItemData.AIR::equals));
    }

    /**
     * Does something that opens a menu.
     *
     * @return the title of the chest it is shown as
     */
    String openScreen(Runnable open) throws InterruptedException {
        this.client.forget(ContainerOpenPacket.class);
        this.client.forget(ContainerClosePacket.class);
        this.client.forget(InventoryContentPacket.class);
        this.client.forget(BlockEntityDataPacket.class);
        open.run();
        this.client.await(ContainerOpenPacket.class, packet -> true);
        return this.client.await(BlockEntityDataPacket.class, chest -> chest.getData().containsKey("CustomName")).getData().getString("CustomName");
    }

    void close() throws InterruptedException {
        ContainerOpenPacket open = this.client.await(ContainerOpenPacket.class, packet -> true);
        ContainerClosePacket packet = new ContainerClosePacket();
        packet.setId(open.getId());
        packet.setType(open.getType());
        this.client.send(packet);
        this.client.await(ContainerClosePacket.class, ContainerClosePacket::isServerInitiated);
        // The server can run a command sent in the same tick first, and would then close the menu that opened
        Thread.sleep(SERVER_TICK_MILLIS * 10);
    }

    private List<ItemData> awaitContent(Predicate<List<ItemData>> matches) throws InterruptedException {
        ContainerOpenPacket open = this.client.await(ContainerOpenPacket.class, packet -> true);
        return this.client.await(InventoryContentPacket.class, content -> content.getContainerId() == open.getId() && matches.test(content.getContents())).getContents();
    }

    /**
     * Picks up what is in a slot of the open chest.
     */
    private void take(List<ItemData> items, int slot) {
        ItemData item = items.get(slot);
        ItemStackRequestAction action = new TakeAction(
                item.getCount(),
                slot(ContainerSlotType.LEVEL_ENTITY, slot, item.getNetId()),
                slot(ContainerSlotType.CURSOR, CURSOR, 0)
        );
        ItemStackRequestPacket packet = new ItemStackRequestPacket();
        packet.getRequests().add(new ItemStackRequest(this.nextRequest, new ItemStackRequestAction[] { action }, new String[0]));
        this.nextRequest -= 2;

        this.client.forget(InventoryContentPacket.class);
        this.client.send(packet);
    }

    private static ItemStackRequestSlotData slot(ContainerSlotType container, int slot, int netId) {
        return new ItemStackRequestSlotData(container, slot, netId, new FullContainerName(container, null));
    }

    private static boolean isNamed(ItemData item, String name) {
        return item.getDefinition().getIdentifier().endsWith(name);
    }

    private static String lore(ItemData item) {
        return item.getTag() == null ? "" : item.getTag().getCompound("display").getList("Lore", NbtType.STRING).toString();
    }

    private static void expect(String what, boolean passed) {
        if (!passed) {
            throw new IllegalStateException("Failed: " + what);
        }
        System.out.println("Passed: " + what);
    }
}
