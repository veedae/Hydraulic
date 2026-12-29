package org.geysermc.hydraulic.pack;

import com.google.common.collect.ListMultimap;
import com.google.common.collect.Maps;
import com.google.common.collect.Multimap;
import com.google.common.collect.MultimapBuilder;
import com.mojang.logging.LogUtils;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.geysermc.event.Event;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.hydraulic.Constants;
import org.geysermc.hydraulic.HydraulicImpl;
import org.geysermc.hydraulic.client.VanillaClasses;
import org.geysermc.hydraulic.pack.context.PackEventContext;
import org.geysermc.hydraulic.pack.context.PackPostProcessContext;
import org.geysermc.hydraulic.pack.context.PackPreProcessContext;
import org.geysermc.hydraulic.pack.modules.MetadataPackModule;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.geysermc.pack.converter.PackConverter;
import org.geysermc.pack.converter.pipeline.AssetConverters;
import org.geysermc.pack.converter.pipeline.ConverterPipeline;
import org.geysermc.pack.converter.util.NioDirectoryFileTreeReader;
import org.geysermc.pack.converter.util.VanillaPackProvider;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.unnamed.creative.ResourcePack;
import team.unnamed.creative.serialize.minecraft.MinecraftResourcePackReader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Manages packs within Hydraulic. Most of the pack conversion
 * management is done within this class, and it is also responsible
 * for loading the packs onto the server.
 */
public class PackManager {
    private static final Logger LOGGER = LogUtils.getLogger();

    static final Set<String> IGNORED_MODS = Set.of(
            // Fabric
            "geyser-fabric",
            "fabric-permissions-api-v0",

            // NeoForge
            "geyser-neoforge",
            "neoforge",
            "minecraft",

            // Common
            "floodgate",
            "mixinextras",
            "cloud"
    );

    private final HydraulicImpl hydraulic;
    private final Path vanillaPath;
    private final List<PackModule<?>> modules = new ArrayList<>();

    private final ListMultimap<String, ModInfo> namespacesToMods = MultimapBuilder.hashKeys().arrayListValues(1).build();
    private final ListMultimap<String, Identifier> modsToBlocks = MultimapBuilder.hashKeys().arrayListValues().build();
    private final ListMultimap<String, Identifier> modsToItems = MultimapBuilder.hashKeys().arrayListValues().build();

    private List<ConverterPipeline<?, ?>> packConverters;
    private ModAssets allAssets;
    private ResourcePack vanillaPack;
    private VanillaClasses vanillaClasses;

    public PackManager(HydraulicImpl hydraulic) {
        this.hydraulic = hydraulic;
        this.vanillaPath = hydraulic.dataFolder(Constants.MOD_ID).resolve("cache/vanilla-pack.zip");
    }

    /**
     * Initializes the pack manager.
     */
    public void initialize() {
        initializeModLookups();

        final Collection<ModInfo> mods = this.hydraulic.mods();
        final Collection<ModInfo> allMods = this.hydraulic.allMods();
        final Map<String, List<ResourcePack>> modPacks = Maps.newHashMapWithExpectedSize(allMods.size());
        for (final ModInfo mod : allMods) {
            modPacks.put(
                mod.id(),
                mod.roots()
                    .stream()
                    .map(path -> readPack(mod, path))
                    .collect(Collectors.toCollection(ArrayList::new))
            );
        }

        try {
            Files.createDirectories(this.getVanillaPath().getParent());
        } catch (IOException e) {
            LOGGER.error("Failed to create cache dir");
        }

        VanillaPackProvider.create(
                this.getVanillaPath(),
                SharedConstants.getCurrentVersion().id(),
                new PackLogListener(LOGGER)
        );

        this.vanillaPack = MinecraftResourcePackReader.minecraft().readFromZipFile(this.getVanillaPath());
        this.allAssets = new ModAssets(allMods, modPacks, this.vanillaPack);
        generateAssets(mods, modPacks);

        this.packConverters = new ArrayList<>(AssetConverters.converters(hydraulic.isDev()));
        this.packConverters.remove(AssetConverters.MODEL); // Added by the modules for the models they need
        this.packConverters.remove(AssetConverters.MANIFEST);

        for (PackModule<?> module : ServiceLoader.load(PackModule.class)) {
            this.modules.add(module);

            GeyserApi.api().eventBus().register(this.hydraulic, module);
            module.eventListeners().forEach((eventClass, listeners) -> {
                GeyserApi.api().eventBus().subscribe(this.hydraulic, eventClass, this::callEvents);
            });

            for (ModInfo mod : mods) {
                if (shouldIgnoreMod(mod)) {
                    continue;
                }

                if (module.hasPreProcessors()) {
                    try {
                        module.preProcess0(new PackPreProcessContext(this.hydraulic, mod, module, modPacks.get(mod.id()), this.allAssets, this.vanillaPack));
                    } catch (Throwable t) {
                        LOGGER.error("Failed to pre-process mod {} for module {}", mod.id(), module.getClass().getSimpleName(), t);
                    }
                }
            }
        }

        GeyserApi.api().eventBus().register(this.hydraulic, new PackListener(this.hydraulic, this));
    }

    /**
     * Adds the assets that mods don't have in their jars.
     */
    private void generateAssets(Collection<ModInfo> mods, Map<String, List<ResourcePack>> modPacks) {
        for (AssetGenerator generator : ServiceLoader.load(AssetGenerator.class)) {
            for (ModInfo mod : mods) {
                ResourcePack pack = ResourcePack.resourcePack();
                try {
                    generator.generate(mod, this.allAssets, pack);
                } catch (Throwable t) {
                    LOGGER.error("Failed to generate assets for mod {}", mod.id(), t);
                }

                this.allAssets.replace(pack);
                modPacks.get(mod.id()).add(pack);
            }
        }
    }

    /**
     * Reads the resource pack in one of a mod's roots. A pack that can't be read is treated as empty,
     * so a single broken mod won't stop the server from starting.
     *
     * @param mod the mod the root is from
     * @param root the root to read
     * @return the resource pack
     */
    private static ResourcePack readPack(ModInfo mod, Path root) {
        try {
            return MinecraftResourcePackReader.minecraft().read(NioDirectoryFileTreeReader.read(root));
        } catch (Exception e) {
            LOGGER.error("Failed to read the assets of mod {}", mod.id(), e);
            return ResourcePack.resourcePack();
        }
    }

    /**
     * Creates the pack for the given mod.
     *
     * @param mod the mod to create the pack for
     * @param packPath the path to the pack
     * @return {@code true} if the pack was created, {@code false} otherwise
     */
    @SuppressWarnings({ "rawtypes", "unchecked" })
    boolean createPack(@NotNull ModInfo mod, @NotNull Path packPath) {
        List<ConverterPipeline<?, ?>> pipelines = new ArrayList<>(packConverters);
        pipelines.add(AssetConverters.create(new MetadataPackModule(mod)));
        for (PackModule<?> module : this.modules) {
            pipelines.addAll(module.converters(mod));
        }

        PackConverter converter = new PackConverter()
                .packName(mod.name())
                .logListener(new PackLogListener(LoggerFactory.getLogger(LOGGER.getName() + "/" + mod.id())))
                .converters(pipelines)
                .output(packPath)
                .vanillaPackPath(vanillaPath)
                .vanillaPackVersion(SharedConstants.getCurrentVersion().id())
                .textureSubdirectory(mod.namespace())
                .packageHandler(new PackPackager());

        converter.postProcessor((javaPack, bedrockPack) -> {
            for (PackModule<?> module : this.modules) {
                PackPostProcessContext context = new PackPostProcessContext(this.hydraulic, mod, module, converter, javaPack, bedrockPack, packPath, this.allAssets);
                if (!module.test(context)) {
                    continue;
                }

                module.postProcess0(context);
            }
        });

        try {
            for (final Path root : mod.roots()) {
                converter.input(root, false).convert();
            }
        } catch (IOException ex) {
            LOGGER.error("Failed to convert mod {} to pack", mod.id(), ex);
            return false;
        }

        // Now export the pack
        try {
            Files.createDirectories(packPath.getParent());
            converter.pack();
        } catch (IOException ex) {
            LOGGER.error("Failed to export pack for mod {}", mod.id(), ex);
            return false;
        }

        return Files.exists(packPath);
    }

    private void callEvents(@NotNull Event event) {
        for (ModInfo mod : this.hydraulic.mods()) {
            if (shouldIgnoreMod(mod)) {
                continue;
            }

            this.callEvent(mod, event);
        }
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private void callEvent(@NotNull ModInfo mod, @NotNull Event event) {
        for (PackModule<?> module : this.modules) {
            module.call(event.getClass(), new PackEventContext(this.hydraulic, mod, module, event));
        }
    }

    private void initializeModLookups() {
        // Step 1: Lookup which namespaces are contained by which mods
        final Multimap<String, ModInfo> namespacesToMods = this.namespacesToMods;
        namespacesToMods.clear();
        for (final ModInfo mod : hydraulic.mods()) {
            for (final Path root : mod.roots()) {
                final Path assets = root.resolve("assets");
                if (!Files.isDirectory(assets)) continue;
                try (Stream<Path> stream = Files.list(assets)) {
                    stream.filter(Files::isDirectory)
                        .map(Path::getFileName)
                        .map(Path::toString)
                        .filter(namespace -> !namespace.equals("minecraft"))
                        .forEach(namespace -> namespacesToMods.put(namespace, mod));
                } catch (IOException e) {
                    LOGGER.error("Failed to list namespaces for mod {}", mod.id(), e);
                }
            }
        }

        // Step 2: Use namespace information to lookup which mods contain what block and item models
        this.modsToBlocks.clear();
        BuiltInRegistries.BLOCK.keySet().stream()
            .filter(id -> !id.getNamespace().equals("minecraft"))
            .forEach(id -> this.registerAssetOwner(this.modsToBlocks, id, id, "blockstates", "block state"));

        this.modsToItems.clear();
        BuiltInRegistries.ITEM.keySet().stream()
            .filter(id -> !id.getNamespace().equals("minecraft"))
            .forEach(id -> Optional.ofNullable(BuiltInRegistries.ITEM.getValue(id).components().get(DataComponents.ITEM_MODEL))
                .ifPresentOrElse(
                    model -> this.registerAssetOwner(this.modsToItems, id, model, "items", "item"),
                    () -> LOGGER.warn("Failed to find item model component for item {}, skipping", id)
                ));
    }

    /**
     * Finds which mod provides the asset file for a block or item, and adds the mapping to {@code target}.
     * If the file doesn't exist, the block or item is still shown as missing like on Java, as part of the mod it's named after.
     *
     * @param target mod ID to entry map to record into
     * @param id the registry ID being looked up
     * @param assetId the asset to look for
     * @param assetType the asset directory, e.g. {@code blockstates} or {@code items}
     * @param description entry type name used when logging
     */
    private void registerAssetOwner(Multimap<String, Identifier> target, Identifier id, Identifier assetId, String assetType, String description) {
        final String assetPath = "assets/" + assetId.getNamespace() + "/" + assetType + "/" + assetId.getPath() + ".json";
        final List<ModInfo> candidates = this.namespacesToMods.get(id.getNamespace());
        candidates.stream()
            .filter(mod -> mod.resolveFile(assetPath) != null)
            .findFirst()
            .or(() -> this.hydraulic.mods().stream().filter(mod -> mod.id().equals(id.getNamespace())).findFirst())
            .or(() -> candidates.stream().findFirst())
            .ifPresentOrElse(
                mod -> target.put(mod.id(), id),
                () -> LOGGER.warn("Failed to find the mod that {} {} is from, skipping", description, id)
            );
    }

    public boolean shouldIgnoreMod(ModInfo mod) {
        return IGNORED_MODS.contains(mod.id()) || hydraulic.getConfig().ignoredMods().contains(mod.id());
    }

    public ListMultimap<String, ModInfo> getNamespacesToMods() {
        return namespacesToMods;
    }

    public ListMultimap<String, Identifier> getModsToBlocks() {
        return modsToBlocks;
    }

    public ListMultimap<String, Identifier> getModsToItems() {
        return modsToItems;
    }

    public Path getVanillaPath() {
        return vanillaPath;
    }

    /**
     * Gets the classes of vanilla's client that are kept to run the code of mods.
     *
     * @return the classes
     */
    @NotNull
    public VanillaClasses vanillaClasses() {
        if (this.vanillaClasses == null) {
            this.vanillaClasses = new VanillaClasses(this.vanillaPath);
        }
        return this.vanillaClasses;
    }
}
