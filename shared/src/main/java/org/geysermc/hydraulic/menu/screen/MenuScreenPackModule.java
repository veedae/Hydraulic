package org.geysermc.hydraulic.menu.screen;

import com.google.auto.service.AutoService;
import com.google.gson.JsonObject;
import net.kyori.adventure.key.Key;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.geysermc.conduit.ConduitContext;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineResourcePacksEvent;
import org.geysermc.hydraulic.compat.CompatManager;
import org.geysermc.hydraulic.menu.MenuLayout;
import org.geysermc.hydraulic.pack.PackModule;
import org.geysermc.hydraulic.pack.context.PackEventContext;
import org.geysermc.hydraulic.pack.context.PackPostProcessContext;
import org.geysermc.hydraulic.util.ImageUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import team.unnamed.creative.texture.Texture;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Makes the chests shown for modded menus look like the menus' Java screens.
 */
@AutoService(PackModule.class)
public class MenuScreenPackModule extends PackModule<MenuScreenPackModule> {
    private final Map<String, List<MenuScreen>> screens = new HashMap<>();

    public MenuScreenPackModule() {
        // Creating menus needs a world to put a player in, which is there once the packs are defined
        this.listenOn(GeyserDefineResourcePacksEvent.class, this::findScreens);
        this.postProcess(this::postProcess);
    }

    private void findScreens(@NotNull PackEventContext<GeyserDefineResourcePacksEvent, MenuScreenPackModule> context) {
        String namespace = context.mod().namespace();
        CompatManager compat = context.hydraulic().compat();
        Map<Identifier, AbstractContainerMenu> menus = new MenuCreator(context.hydraulic().server()).create(namespace);
        List<Identifier> types = Stream.of(BuiltInRegistries.MENU.keySet(), compat.screens(), menus.keySet())
                .flatMap(Set::stream)
                .filter(type -> type.getNamespace().equals(namespace))
                .distinct()
                .toList();
        ConduitContext code = types.isEmpty() ? null : context.modCode();
        if (code == null) {
            return;
        }

        List<MenuScreen> found = new ArrayList<>();
        try (code) {
            ScreenScanner scanner = new ScreenScanner(code, context.logger());
            for (Identifier type : types) {
                MenuScreen screen = findScreen(scanner, type, menus.get(type), compat.screen(type));
                if (screen != null) {
                    MenuScreens.add(screen);
                    found.add(screen);
                }
            }
        }
        context.logger().info("Menu screens to convert: {} of {} in mod {}", found.size(), types.size(), context.mod().id());
        this.screens.put(context.mod().id(), found);
    }

    @Nullable
    private static MenuScreen findScreen(@NotNull ScreenScanner scanner, @NotNull Identifier type, @Nullable AbstractContainerMenu menu, @Nullable ScreenLayout known) {
        ScreenLayout layout = menu == null ? known : ScreenLayout.of(menu);
        if (layout == null) {
            MenuScreens.addUnknown(type);
            return null;
        }

        ScreenBackground background = layout.slots().size() > MenuLayout.MAX_CELLS ? null : scanner.background(layout.menu(), menu);
        return background == null ? null : new MenuScreen(type, background, layout);
    }

    private void postProcess(@NotNull PackPostProcessContext<MenuScreenPackModule> context) {
        ScreenUi ui = new ScreenUi(context.mod().id());
        for (MenuScreen screen : this.screens.getOrDefault(context.mod().id(), List.of())) {
            BufferedImage background = screen.background().draw(key -> texture(context, key));
            if (background == null) {
                context.logger().debug("The textures of {} are missing", screen.type());
                continue;
            }

            try {
                context.bedrockResourcePack().addExtraFile(ImageUtil.toPng(background), ui.texture(screen) + ".png");
                ui.add(screen);
            } catch (IOException e) {
                context.logger().error("Failed to save the screen of {}", screen.type(), e);
            }
        }

        for (Map.Entry<String, JsonObject> file : ui.files().entrySet()) {
            context.bedrockResourcePack().addExtraFile(file.getValue(), file.getKey());
        }
    }

    @Override
    public boolean test(@NotNull PackPostProcessContext<MenuScreenPackModule> context) {
        return !this.screens.getOrDefault(context.mod().id(), List.of()).isEmpty();
    }

    @Nullable
    private static BufferedImage texture(@NotNull PackPostProcessContext<MenuScreenPackModule> context, @NotNull Key key) {
        Texture texture = context.javaResourcePack().texture(key);
        if (texture == null) {
            texture = context.hydraulic().getPackManager().getVanillaPack().texture(key);
        }
        return texture == null ? null : ImageUtil.read(texture.data());
    }
}
