package org.geysermc.hydraulic.compat;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.MenuType;
import org.geysermc.hydraulic.Constants;
import org.geysermc.hydraulic.platform.HydraulicBootstrap;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.jetbrains.annotations.NotNull;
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

/**
 * Finds the compat folders, which fix what Hydraulic can't convert on its own for a mod.
 * <p>
 * The folder for a mod is {@code hydraulic/<mod id>} in any mod's jar, or {@code compat/<mod id>} in Hydraulic's
 * config folder. Its {@value #DEFINITION_FILE} is read as a {@link CompatDefinition}, and its {@code assets} are used
 * instead of the mod's own.
 */
public class CompatManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(CompatManager.class);

    private static final String DEFINITION_FILE = "compat.json";

    private final Map<String, ModInfo> mods = new LinkedHashMap<>();
    private final Map<Identifier, MenuCompat> menus = new HashMap<>();
    private final Map<String, List<ActionCompat>> actions = new HashMap<>();

    public CompatManager(@NotNull HydraulicBootstrap bootstrap) {
        // The first one found wins, so what a server owner adds comes before what mods ship
        List<Path> parents = new ArrayList<>();
        parents.add(bootstrap.dataFolder(Constants.MOD_ID).resolve("compat"));
        for (ModInfo mod : bootstrap.allMods()) {
            mod.roots().forEach(root -> parents.add(root.resolve("hydraulic")));
        }

        for (ModInfo mod : bootstrap.allMods()) {
            List<Path> folders = parents.stream().map(parent -> parent.resolve(mod.id())).filter(Files::isDirectory).toList();
            this.mods.put(mod.id(), mod.withOverrides(folders));
            folders.stream().map(folder -> folder.resolve(DEFINITION_FILE)).filter(Files::exists).forEach(file -> this.load(mod, file));
        }
    }

    private void load(@NotNull ModInfo mod, @NotNull Path file) {
        try (Reader reader = Files.newBufferedReader(file)) {
            CompatDefinition definition = CompatDefinition.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow(JsonParseException::new);
            definition.menus().forEach(this.menus::putIfAbsent);
            this.actions.computeIfAbsent(mod.id(), id -> new ArrayList<>()).addAll(definition.actions());
        } catch (IOException | JsonParseException e) {
            LOGGER.error("Failed to load {}", file.toUri(), e);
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
    public MenuCompat menu(@NotNull MenuType<?> type) {
        return this.menus.getOrDefault(BuiltInRegistries.MENU.getKey(type), MenuCompat.EMPTY);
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
}
