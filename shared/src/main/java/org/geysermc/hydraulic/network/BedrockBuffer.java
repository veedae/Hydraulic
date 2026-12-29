package org.geysermc.hydraulic.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

/**
 * A buffer that knows whether Geyser reads it for a Bedrock player. Geyser drops any packet that has an id of something
 * a mod registers, such as the whole inventory of a player because of a single item.
 */
public interface BedrockBuffer {
    /**
     * Gets if Geyser reads the buffer.
     *
     * @return true if it does
     */
    boolean hydraulic$isBedrock();

    /**
     * Marks the buffer as one Geyser reads.
     */
    void hydraulic$markBedrock();

    /**
     * Gets if Geyser reads a buffer.
     *
     * @param buffer the buffer
     * @return true if it does
     */
    static boolean isBedrock(@NotNull RegistryFriendlyByteBuf buffer) {
        return ((BedrockBuffer) buffer).hydraulic$isBedrock();
    }
}
