package org.geysermc.hydraulic.menu.screen;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The menus with a Bedrock screen that looks like their Java one.
 */
public final class MenuScreens {
    private static final Map<Identifier, MenuScreen> SCREENS = new ConcurrentHashMap<>();
    private static final Set<Identifier> UNKNOWN = ConcurrentHashMap.newKeySet();

    private MenuScreens() {
    }

    static void add(@NotNull MenuScreen screen) {
        SCREENS.put(screen.type(), screen);
    }

    static void addUnknown(@NotNull Identifier type) {
        UNKNOWN.add(type);
    }

    /**
     * Gets whether it is unknown where a menu has its slots until a player opens it.
     *
     * @param type the menu type
     * @return whether the menu can't be created without a player
     */
    public static boolean isUnknown(@NotNull Identifier type) {
        return UNKNOWN.contains(type) || !BuiltInRegistries.MENU.containsKey(type);
    }

    /**
     * Gets the screen of a menu.
     *
     * @param type the menu type
     * @return the screen, or {@code null} if its Java one couldn't be read
     */
    @Nullable
    public static MenuScreen get(@NotNull Identifier type) {
        return SCREENS.get(type);
    }
}
