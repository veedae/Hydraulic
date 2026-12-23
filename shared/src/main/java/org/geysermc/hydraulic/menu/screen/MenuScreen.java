package org.geysermc.hydraulic.menu.screen;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

/**
 * A menu with a Bedrock screen that looks like its Java one.
 *
 * @param type the menu type
 * @param background what is drawn behind the slots
 * @param layout where the slots are
 */
public record MenuScreen(@NotNull Identifier type, @NotNull ScreenBackground background, @NotNull ScreenLayout layout) {
    /** Formatting codes without a meaning. Geyser would add resets around the others. */
    private static final String UNUSED_CODES = "wxyz";

    /**
     * Gets the formatting codes that tell the Bedrock client which screen to show. They are put in front of the title,
     * where players don't see them.
     *
     * @return the formatting codes, which are different for each menu
     */
    @NotNull
    public String marker() {
        int hash = this.type.toString().hashCode();
        StringBuilder marker = new StringBuilder();
        for (int shift = 0; shift < Integer.SIZE; shift += 2) {
            marker.append('§').append(UNUSED_CODES.charAt(hash >>> shift & 3));
        }
        return marker.append("§r").toString();
    }

    /**
     * Adds the marker to a title.
     *
     * @param title the title
     * @return the title that opens this screen
     */
    @NotNull
    public Component mark(@NotNull Component title) {
        return Component.literal(this.marker()).append(title);
    }
}
