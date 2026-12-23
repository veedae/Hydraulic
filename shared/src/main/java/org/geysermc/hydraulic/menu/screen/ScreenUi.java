package org.geysermc.hydraulic.menu.screen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.geysermc.hydraulic.Constants;
import org.geysermc.hydraulic.menu.MenuLayout;
import org.geysermc.pack.bedrock.resource.BedrockResourcePack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.awt.Rectangle;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Writes the Bedrock UI files for the menus of a mod.
 * <p>
 * Every screen extends the panel in {@value #TEMPLATE_FILE}, which is in Hydraulic's own pack. Bedrock's chest screens
 * are changed to show it when the title has the screen's {@link MenuScreen#marker() marker}.
 */
public final class ScreenUi {
    private static final String TEMPLATE_RESOURCE = "hydraulic/menu.json";
    private static final String TEMPLATE_FILE = "ui/hydraulic/menu.json";
    private static final String TEMPLATE_NAMESPACE = "hydraulic_menu";
    private static final String CHEST_FILE = "ui/chest_screen.json";
    private static final String DEFINITIONS_FILE = "ui/_ui_defs.json";
    /** Bedrock has a different screen for chests with more rows than this. */
    private static final int SMALL_CHEST_ROWS = 3;

    private static final int SLOT_SIZE = 18;
    /** Java's slot positions are of the item, which is a pixel into the slot. */
    private static final int SLOT_BORDER = 1;
    private static final int EXTRAS_GAP = 4;
    private static final int EXTRAS_PER_COLUMN = 9;

    private final String modId;
    private final String namespace;
    private final JsonObject screens = new JsonObject();
    private final JsonArray smallChests = new JsonArray();
    private final JsonArray largeChests = new JsonArray();

    ScreenUi(@NotNull String modId) {
        this.modId = modId;
        this.namespace = Constants.MOD_ID + "_" + modId;
        this.screens.addProperty("namespace", this.namespace);
    }

    /**
     * Adds what the screens of all mods have in common, which is only needed once.
     *
     * @param pack the pack to add it to
     */
    public static void addTemplate(@NotNull BedrockResourcePack pack) {
        try (InputStream template = ScreenUi.class.getClassLoader().getResourceAsStream(TEMPLATE_RESOURCE)) {
            pack.addExtraFile(template.readAllBytes(), TEMPLATE_FILE);
            pack.addExtraFile(definitions(TEMPLATE_FILE), DEFINITIONS_FILE);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read " + TEMPLATE_RESOURCE, e);
        }
    }

    /**
     * Gets where the background of a screen goes in the pack.
     *
     * @param screen the screen
     * @return the path, without the extension
     */
    @NotNull
    String texture(@NotNull MenuScreen screen) {
        return "textures/ui/" + Constants.MOD_ID + "/" + this.modId + "/" + screen.type().getPath();
    }

    /**
     * Adds a screen, which has to have a layout.
     *
     * @param screen the screen
     */
    void add(@NotNull MenuScreen screen) {
        String name = screen.type().getPath().replace('/', '_');
        ScreenBackground background = screen.background();
        Rectangle area = background.area();
        ScreenLayout layout = screen.layout();

        JsonObject panel = new JsonObject();
        panel.addProperty("$texture", this.texture(screen));
        panel.add("$texture_size", pair(area.width, area.height));
        panel.add("$texture_offset", pair(area.x, area.y));
        panel.add("$screen_size", pair(background.width(), background.height()));
        panel.addProperty("$slots", this.namespace + "." + name + "_slots");
        addGrid(panel, "inventory", layout.inventory().orElse(null));
        addGrid(panel, "hotbar", layout.hotbar().orElse(null));
        this.screens.add(name + "@" + TEMPLATE_NAMESPACE + ".panel", panel);
        this.screens.add(name + "_slots", slots(layout, area.x + area.width + EXTRAS_GAP));

        JsonObject variant = new JsonObject();
        variant.addProperty("requires", "(not (($container_title - '" + screen.marker() + "') = $container_title))");
        variant.addProperty("$screen_content", this.namespace + "." + name);
        (MenuLayout.screenRows(layout) <= SMALL_CHEST_ROWS ? this.smallChests : this.largeChests).add(variant);
    }

    private static void addGrid(@NotNull JsonObject panel, @NotNull String name, @Nullable ScreenLayout.Position position) {
        panel.addProperty("$show_" + name, position != null);
        if (position != null) {
            panel.add("$" + name + "_offset", pair(position.x() - SLOT_BORDER, position.y() - SLOT_BORDER));
        }
    }

    /**
     * Places the slots where the Java screen has them, and those for the buttons and values to the right of it.
     *
     * @param layout where the Java screen has its slots
     * @param extrasX the horizontal position of the slots for the buttons and values
     */
    @NotNull
    private static JsonObject slots(@NotNull ScreenLayout layout, int extrasX) {
        JsonArray controls = new JsonArray();
        for (ScreenLayout.Position position : layout.slots()) {
            controls.add(slot(controls.size(), position.x() - SLOT_BORDER, position.y() - SLOT_BORDER));
        }

        int extras = MenuLayout.screenRows(layout) * 9 - layout.slots().size();
        for (int i = 0; i < extras; i++) {
            controls.add(slot(controls.size(), extrasX + i / EXTRAS_PER_COLUMN * SLOT_SIZE, EXTRAS_GAP + i % EXTRAS_PER_COLUMN * SLOT_SIZE));
        }

        JsonObject slots = new JsonObject();
        slots.addProperty("type", "collection_panel");
        slots.addProperty("collection_name", "container_items");
        slots.add("controls", controls);
        return slots;
    }

    @NotNull
    private static JsonObject slot(int index, int x, int y) {
        JsonObject properties = new JsonObject();
        properties.addProperty("collection_index", index);
        properties.add("offset", pair(x, y));

        JsonObject slot = new JsonObject();
        slot.add("slot_" + index + "@" + TEMPLATE_NAMESPACE + ".slot", properties);
        return slot;
    }

    /**
     * Gets the files to add to the pack.
     *
     * @return the files by their path, which are empty if there are no screens
     */
    @NotNull
    Map<String, JsonObject> files() {
        Map<String, JsonObject> files = new LinkedHashMap<>();
        if (this.smallChests.isEmpty() && this.largeChests.isEmpty()) {
            return files;
        }

        String screensFile = "ui/hydraulic/" + this.modId + ".json";
        files.put(screensFile, this.screens);
        files.put(DEFINITIONS_FILE, definitions(screensFile));

        JsonObject chests = new JsonObject();
        chests.addProperty("namespace", "chest");
        if (!this.smallChests.isEmpty()) {
            chests.add("small_chest_screen", addVariables(this.smallChests));
        }
        if (!this.largeChests.isEmpty()) {
            chests.add("large_chest_screen", addVariables(this.largeChests));
        }
        files.put(CHEST_FILE, chests);
        return files;
    }

    /**
     * Creates the file that tells Bedrock which UI files a pack adds.
     *
     * @param file the UI file
     * @return the content of the file
     */
    @NotNull
    private static JsonObject definitions(@NotNull String file) {
        JsonArray files = new JsonArray();
        files.add(file);
        JsonObject definitions = new JsonObject();
        definitions.add("ui_defs", files);
        return definitions;
    }

    @NotNull
    private static JsonObject addVariables(@NotNull JsonArray variables) {
        JsonObject modification = new JsonObject();
        modification.addProperty("array_name", "variables");
        modification.addProperty("operation", "insert_back");
        modification.add("value", variables);

        JsonArray modifications = new JsonArray();
        modifications.add(modification);
        JsonObject element = new JsonObject();
        element.add("modifications", modifications);
        return element;
    }

    @NotNull
    private static JsonArray pair(int first, int second) {
        JsonArray pair = new JsonArray();
        pair.add(first);
        pair.add(second);
        return pair;
    }
}
