package org.geysermc.hydraulic.testclient;

import java.net.InetSocketAddress;
import java.util.Arrays;

/**
 * Opens the menus of blocks from other mods and shows how each of them arrives on Bedrock.
 * <p>
 * Arguments: the port, followed by the blocks to open.
 */
public final class BlockMenuCheck {
    private static final String SCREEN_TITLE = ".*(§[wxyz]){16}§r.*";

    private BlockMenuCheck() {
    }

    public static void main(String[] args) throws InterruptedException {
        try (BedrockTestClient client = new BedrockTestClient("BlockMenuCheck")) {
            client.join(new InetSocketAddress("127.0.0.1", Integer.parseInt(args[0])));
            MenuCheck menus = new MenuCheck(client);
            for (String block : Arrays.asList(args).subList(1, args.length)) {
                try {
                    String title = menus.openScreen("block " + block);
                    System.out.println(block + ": " + (title.matches(SCREEN_TITLE) ? "its own screen" : "a chest") + ", titled " + title.replaceAll("§.", ""));
                    menus.close();
                } catch (IllegalStateException e) {
                    System.out.println(block + ": no menu opened");
                }
            }
        }
    }
}
