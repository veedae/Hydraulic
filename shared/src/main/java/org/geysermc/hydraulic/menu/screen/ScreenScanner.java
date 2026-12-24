package org.geysermc.hydraulic.menu.screen;

import net.kyori.adventure.key.Key;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.Summary;
import org.geysermc.conduit.Value;
import org.geysermc.conduit.VirtualMachine;
import org.geysermc.conduit.VirtualMachineFactory;
import org.geysermc.conduit.asm.ClassInfo;
import org.geysermc.hydraulic.entity.runtime.ValueEvaluator;
import org.geysermc.hydraulic.entity.runtime.ValueEvaluator.ClientObject;
import org.geysermc.hydraulic.util.ModClasses;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.constant.ClassDesc;
import java.lang.reflect.AccessFlag;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds what the menu screens of a mod draw behind their slots, by reading the mod's client code.
 */
public final class ScreenScanner {
    static final String CONSTRUCTOR = "<init>";
    static final String VANILLA_SCREENS = "net/minecraft/client/gui/screens/inventory/";
    private static final String MINECRAFT = "net/minecraft/";
    /** The arguments that Minecraft creates a screen with, after the menu. */
    private static final List<ClassDesc> SCREEN_ARGUMENTS = List.of(
            ClassDesc.of("net.minecraft.world.entity.player.Inventory"), ClassDesc.of("net.minecraft.network.chat.Component")
    );

    private final ConduitContext context;
    private final Logger logger;
    private final ScreenReader reader;
    private final Map<ClassDesc, String> screens = new HashMap<>();

    public ScreenScanner(@NotNull ConduitContext context, @NotNull Logger logger) {
        this.context = context;
        this.logger = logger;
        this.reader = new ScreenReader(new ClientCode(context), logger);

        for (ClassInfo type : ModClasses.list(context)) {
            ClassDesc menu = this.isMenuScreen(type) ? this.menu(type.name()) : null;
            if (menu != null) {
                this.screens.putIfAbsent(menu, type.name());
            }
        }
    }

    /**
     * Checks whether a class extends one of vanilla's screens for menus.
     */
    private boolean isMenuScreen(@NotNull ClassInfo type) {
        String superclass = type.superName();
        while (superclass != null && !superclass.startsWith(VANILLA_SCREENS)) {
            ClassModel code = this.read(superclass);
            superclass = code == null ? null : code.superclass().map(ClassEntry::asInternalName).orElse(null);
        }
        return superclass != null;
    }

    /**
     * Finds the menu that a screen is for. How screens are registered differs between mods and loaders, but they all
     * take their menu in the constructor.
     *
     * @return the class of the menu, or {@code null} if the screen isn't opened by the server
     */
    @Nullable
    private ClassDesc menu(@NotNull String screen) {
        ClassModel code = this.read(screen);
        if (code == null || code.flags().has(AccessFlag.ABSTRACT)) {
            return null;
        }

        return code.methods().stream()
                .filter(method -> method.methodName().equalsString(CONSTRUCTOR))
                .map(method -> method.methodTypeSymbol().parameterList())
                .filter(arguments -> arguments.size() == 3 && arguments.subList(1, 3).equals(SCREEN_ARGUMENTS))
                .map(List::getFirst)
                .findFirst().orElse(null);
    }

    @Nullable
    private ClassModel read(@NotNull String className) {
        return ModClasses.read(this.context, className);
    }

    /**
     * Finds what the screen of a menu draws.
     *
     * @param menuClass the name of the menu's class
     * @param menu a menu to draw the screen of, or {@code null} if it can't be created. What depends on the menu is
     *     left out then
     * @return the background, or {@code null} if it couldn't be read
     */
    @Nullable
    public ScreenBackground background(@NotNull String menuClass, @Nullable AbstractContainerMenu menu) {
        String screen = this.screen(menuClass);
        if (screen == null) {
            this.logger.debug("Could not find the screen of {}", menuClass);
            return null;
        }

        try {
            return this.reader.read(screen, menu == null ? new ClientObject(menuClass, Map.of()) : menu);
        } catch (RuntimeException | LinkageError e) {
            this.logger.debug("Could not find what {} draws", screen, e);
            return null;
        }
    }

    /**
     * Finds the screen of a menu, which can also be a screen for one of the menu's superclasses.
     */
    @Nullable
    private String screen(@NotNull String menu) {
        ClassModel code = this.read(menu.replace('.', '/'));
        while (code != null && !code.thisClass().asInternalName().startsWith(MINECRAFT)) {
            String screen = this.screens.get(code.thisClass().asSymbol());
            if (screen != null) {
                return screen;
            }
            code = code.superclass().map(superclass -> this.read(superclass.asInternalName())).orElse(null);
        }
        return null;
    }
}
