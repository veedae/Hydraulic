package org.geysermc.hydraulic.compat;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.commands.arguments.NbtPathArgument.NbtPath;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.geysermc.hydraulic.Constants;
import org.geysermc.hydraulic.menu.screen.ScreenLayout;
import org.geysermc.hydraulic.platform.HydraulicBootstrap;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Finds the compat folders, which fix what Hydraulic can't convert on its own for a mod.
 * <p>
 * The folder for a mod is {@code hydraulic/<mod id>} in any mod's jar, or {@code compat/<mod id>} in Hydraulic's
 * config folder. Its {@value #DEFINITION_FILE} is read as a {@link CompatDefinition}, its {@value #SCREENS_FILE} has
 * the {@link ScreenLayout} of menus, and its {@code assets} are used instead of the mod's own.
 */
public class CompatManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(CompatManager.class);

    private static final String DEFINITION_FILE = "compat.json";
    private static final String SCREENS_FILE = "screens.json";
    private static final Codec<Map<Identifier, ScreenLayout>> SCREENS_CODEC = Codec.unboundedMap(Identifier.CODEC, ScreenLayout.CODEC);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path configFolder;
    private final Map<String, ModInfo> mods = new LinkedHashMap<>();
    private final Map<Identifier, MenuCompat> menus = new HashMap<>();
    private final Map<String, List<ActionCompat>> actions = new HashMap<>();
    private final Map<Identifier, List<PartCompat>> parts = new HashMap<>();
    private final Map<Identifier, Map<NbtPath, Vec3>> items = new HashMap<>();
    private final Map<Identifier, ScreenLayout> screens = new HashMap<>();
    private final ModelFormats models = new ModelFormats();

    public CompatManager(@NotNull HydraulicBootstrap bootstrap) {
        // The first one found wins, so what a server owner adds comes before what mods ship
        this.configFolder = bootstrap.dataFolder(Constants.MOD_ID).resolve("compat");
        List<Path> parents = new ArrayList<>();
        parents.add(this.configFolder);
        for (ModInfo mod : bootstrap.allMods()) {
            mod.roots().forEach(root -> parents.add(root.resolve("hydraulic")));
        }

        for (ModInfo mod : bootstrap.allMods()) {
            List<Path> folders = parents.stream().map(parent -> parent.resolve(mod.id())).filter(Files::isDirectory).toList();
            this.mods.put(mod.id(), mod.withOverrides(folders));
            for (Path folder : folders) {
                CompatDefinition definition = load(folder.resolve(DEFINITION_FILE), CompatDefinition.CODEC, CompatDefinition.EMPTY);
                definition.menus().forEach(this.menus::putIfAbsent);
                this.actions.computeIfAbsent(mod.id(), id -> new ArrayList<>()).addAll(definition.actions());
                definition.parts().forEach(this.parts::putIfAbsent);
                definition.items().forEach(this.items::putIfAbsent);
                this.models.add(definition.models());
                load(folder.resolve(SCREENS_FILE), SCREENS_CODEC, Map.of()).forEach(this.screens::putIfAbsent);
            }
        }
    }

    @NotNull
    private static <T> T load(@NotNull Path file, @NotNull Codec<T> codec, @NotNull T fallback) {
        if (!Files.exists(file)) {
            return fallback;
        }

        try (Reader reader = Files.newBufferedReader(file)) {
            return codec.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow(JsonParseException::new);
        } catch (IOException | JsonParseException e) {
            LOGGER.error("Failed to load {}", file.toUri(), e);
            return fallback;
        }
    }

    /**
     * Adds the compat folders to mods.
     *
     * @param mods the mods
     * @return the same mods, with the files in their compat folders replacing their own
     */
    @NotNull
    public Collection<ModInfo> apply(@NotNull Collection<ModInfo> mods) {
        return mods.stream().map(mod -> this.mods.getOrDefault(mod.id(), mod)).toList();
    }

    /**
     * Gets the fixes for a menu.
     *
     * @param type the type of the menu
     * @return the fixes, which are empty if there are none
     */
    @NotNull
    public MenuCompat menu(@NotNull Identifier type) {
        return this.menus.getOrDefault(type, MenuCompat.EMPTY);
    }

    /**
     * Gets what a mod's keys do.
     *
     * @param modId the ID of the mod
     * @return the described actions, which are empty if there are none
     */
    @NotNull
    public List<ActionCompat> actions(@NotNull String modId) {
        return this.actions.getOrDefault(modId, List.of());
    }

    /**
     * Gets what a mod's code draws on top of a block.
     *
     * @param block the ID of the block
     * @return the described parts, which are empty if there are none
     */
    @NotNull
    public List<PartCompat> parts(@NotNull Identifier block) {
        return this.parts.getOrDefault(block, List.of());
    }

    /**
     * Gets where a block shows the items it holds.
     *
     * @param block the ID of the block entity
     * @return the places by the path to the items in the data of the block, or {@code null} if nothing says where the mod's
     *     blocks show their items
     */
    @Nullable
    public Map<NbtPath, Vec3> items(@NotNull Identifier block) {
        Map<NbtPath, Vec3> places = this.items.get(block);
        if (places == null && this.items.keySet().stream().anyMatch(id -> id.getNamespace().equals(block.getNamespace()))) {
            return Map.of();
        }
        return places;
    }

    /**
     * Gets how to read the model formats that mods add.
     *
     * @return the model formats
     */
    @NotNull
    public ModelFormats models() {
        return this.models;
    }

    /**
     * Gets the menus with a known {@link ScreenLayout}.
     *
     * @return the types of the menus
     */
    @NotNull
    public Set<Identifier> screens() {
        return this.screens.keySet();
    }

    /**
     * Gets where the Java screen of a menu has its slots.
     *
     * @param type the menu type
     * @return the layout, or {@code null} if no compat folder has it
     */
    @Nullable
    public ScreenLayout screen(@NotNull Identifier type) {
        return this.screens.get(type);
    }

    /**
     * Saves where the Java screen of a menu has its slots, so the menu's pack can have a screen like it from the next
     * start on.
     *
     * @param type the menu type
     * @param layout the layout
     */
    public void learnScreen(@NotNull Identifier type, @NotNull ScreenLayout layout) {
        if (this.screens.putIfAbsent(type, layout) != null) {
            return;
        }

        Path file = this.configFolder.resolve(type.getNamespace()).resolve(SCREENS_FILE);
        Map<Identifier, ScreenLayout> known = new TreeMap<>(load(file, SCREENS_CODEC, Map.of()));
        known.put(type, layout);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(SCREENS_CODEC.encodeStart(JsonOps.INSTANCE, known).getOrThrow()));
            LOGGER.info("Saved the layout of {}, its screen will look like the Java one after a restart", type);
        } catch (IOException e) {
            LOGGER.error("Failed to save {}", file, e);
        }
    }
}
