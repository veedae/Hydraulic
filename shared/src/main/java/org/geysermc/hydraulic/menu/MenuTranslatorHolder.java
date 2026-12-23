package org.geysermc.hydraulic.menu;

/**
 * Implemented by every {@link net.minecraft.server.level.ServerPlayer} to keep the translator for their menus.
 */
public interface MenuTranslatorHolder {
    /**
     * Gets the translator for the menus this player opens.
     *
     * @return the translator
     */
    MenuTranslator hydraulic$menuTranslator();
}
