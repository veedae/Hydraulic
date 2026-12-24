package org.geysermc.hydraulic.menu;

import com.google.common.base.CaseFormat;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import org.geysermc.hydraulic.HydraulicImpl;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Files;

/**
 * The IDs of the menus that mods add.
 */
public final class MenuIds {
    private MenuIds() {
    }

    /**
     * Gets the ID of a menu. Mods with their own way of opening menus don't give them a type, so those are named after
     * the menu's class: {@code SawMenu} becomes {@code examplemod:saw_menu}.
     *
     * @param menu the menu
     * @return the ID, or {@code null} if it is one of vanilla's menus
     */
    @Nullable
    public static Identifier of(@NotNull AbstractContainerMenu menu) {
        MenuType<?> type = type(menu);
        if (type != null) {
            Identifier id = BuiltInRegistries.MENU.getKey(type);
            return id == null || id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE) ? null : id;
        }

        ModInfo mod = mod(menu.getClass());
        return mod == null ? null : Identifier.fromNamespaceAndPath(
                mod.namespace(), CaseFormat.UPPER_CAMEL.to(CaseFormat.LOWER_UNDERSCORE, menu.getClass().getSimpleName())
        );
    }

    @Nullable
    private static MenuType<?> type(@NotNull AbstractContainerMenu menu) {
        try {
            return menu.getType();
        } catch (UnsupportedOperationException e) {
            return null;
        }
    }

    @Nullable
    private static ModInfo mod(@NotNull Class<?> type) {
        String file = type.getName().replace('.', '/') + ".class";
        return HydraulicImpl.instance().mods().stream()
                .filter(mod -> !mod.id().equals(Identifier.DEFAULT_NAMESPACE))
                .filter(mod -> mod.roots().stream().anyMatch(root -> Files.exists(root.resolve(file))))
                .findFirst().orElse(null);
    }
}
