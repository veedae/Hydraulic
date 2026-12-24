package org.geysermc.hydraulic.testclient;

import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.cloudburstmc.protocol.bedrock.packet.InventorySlotPacket;

import java.net.InetSocketAddress;
import java.util.Arrays;

/**
 * Places blocks from other mods, clicks them and shows how each of their menus arrives on Bedrock.
 * The player has to be an operator.
 * <p>
 * Arguments: the port, followed by the blocks to open.
 */
public final class BlockMenuCheck {
    private static final String SCREEN_TITLE = ".*(§[wxyz]){16}§r.*";
    private static final int BLOCK_SLOT = 0;
    private static final int EMPTY_SLOT = 1;

    private final BedrockTestClient client;
    private final MenuCheck menus;

    private BlockMenuCheck(BedrockTestClient client) {
        this.client = client;
        this.menus = new MenuCheck(client);
    }

    public static void main(String[] args) throws InterruptedException {
        try (BedrockTestClient client = new BedrockTestClient("BlockMenuCheck")) {
            client.join(new InetSocketAddress("127.0.0.1", Integer.parseInt(args[0])));
            BlockMenuCheck check = new BlockMenuCheck(client);
            for (String block : Arrays.asList(args).subList(1, args.length)) {
                System.out.println(block + ": " + check.open(block));
            }
        }
    }

    private String open(String block) throws InterruptedException {
        Vector3i pos = this.place(block);
        try {
            String title = this.menus.openScreen(() -> this.client.useItemOn(pos, ItemData.AIR));
            this.menus.close();
            return (title.matches(SCREEN_TITLE) ? "its own screen" : "a chest") + ", titled " + title.replaceAll("§.", "");
        } catch (IllegalStateException e) {
            return "no menu opened";
        }
    }

    private Vector3i place(String block) throws InterruptedException {
        this.client.runCommand("/fill ~2 ~ ~ ~2 ~2 ~ air");
        this.client.selectSlot(BLOCK_SLOT);
        this.client.forget(InventorySlotPacket.class);
        this.client.runCommand("/item replace entity @s hotbar." + BLOCK_SLOT + " with " + block);
        ItemData item = this.client.await(InventorySlotPacket.class, slot -> slot.getSlot() == BLOCK_SLOT && !slot.getItem().equals(ItemData.AIR)).getItem();

        Vector3i pos = this.client.blockPosition().add(2, 0, 0);
        this.client.useItemOn(pos.down(), item);
        this.client.selectSlot(EMPTY_SLOT);
        return pos;
    }
}
