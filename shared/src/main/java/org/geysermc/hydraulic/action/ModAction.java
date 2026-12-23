package org.geysermc.hydraulic.action;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

/**
 * Something a mod does when its Java client asks for it, usually because a key was pressed.
 *
 * @param mod the name of the mod
 * @param name the name to show
 * @param payload what the client would send
 */
public record ModAction(@NotNull String mod, @NotNull String name, @NotNull CustomPacketPayload payload) {
}
