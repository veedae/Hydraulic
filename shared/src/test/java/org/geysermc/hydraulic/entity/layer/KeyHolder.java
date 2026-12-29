package org.geysermc.hydraulic.entity.layer;

import net.minecraft.client.KeyMapping;

/**
 * A class that servers have, but can't create, as its constructor takes one of the client's.
 *
 * @param key the client's part
 */
public record KeyHolder(KeyMapping key) {
}
