package org.geysermc.hydraulic.pack;

import com.google.common.collect.ListMultimap;
import com.google.common.collect.Multimap;
import com.google.common.collect.MultimapBuilder;
import com.mojang.logging.LogUtils;
import net.kyori.adventure.key.Key;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.geysermc.event.Event;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.hydraulic.Constants;
import org.geysermc.hydraulic.HydraulicImpl;
import org.geysermc.hydraulic.block.BlockCopies;
import org.geysermc.hydraulic.block.BlockParts;
import org.geysermc.hydraulic.block.ModelSize;
import org.geysermc.hydraulic.pack.context.PackEventContext;
import org.geysermc.hydraulic.pack.context.PackPostProcessContext;
import org.geysermc.hydraulic.pack.context.PackPreProcessContext;
import org.geysermc.hydraulic.pack.converter.BlockModelConverter;
import org.geysermc.hydraulic.pack.converter.MultipartModelConverter;
import org.geysermc.hydraulic.pack.modules.MetadataPackModule;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.geysermc.hydraulic.util.GeoUtil;
import org.geysermc.pack.bedrock.resource.BedrockResourcePack;
import org.geysermc.pack.converter.PackConverter;
import org.geysermc.pack.converter.pipeline.AssetConverter;
import org.geysermc.pack.converter.pipeline.AssetConverters;
import org.geysermc.pack.converter.pipeline.ConverterPipeline;
import org.geysermc.pack.converter.type.model.BedrockModel;
import org.geysermc.pack.converter.type.model.ModelStitcher;
import org.geysermc.pack.converter.util.LogListener;
import org.geysermc.pack.converter.util.NioDirectoryFileTreeReader;
import org.geysermc.pack.converter.util.VanillaPackProvider;
import org.apache.commons.io.file.PathUtils;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.unnamed.creative.ResourcePack;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.resources.MergeStrategy;
import team.unnamed.creative.serialize.minecraft.MinecraftResourcePackReader;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.Set;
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
    private final BlockCopies blockCopies = new BlockCopies();

    private final Map<String, ResourcePack> modPacks = new LinkedHashMap<>();
    private List<ConverterPipeline<?, ?>> packConverters;
    private ModelStitcher.Provider modelProvider;
    private ResourcePack vanillaPack;

    public PackManager(HydraulicImpl hydraulic) {
        this.hydraulic = hydraulic;
        this.vanillaPath = hydraulic.dataFolder(Constants.MOD_ID).resolve("cache/vanilla-assets.zip");
    }

    /**
     * Initializes the pack manager.
     */
    public void initialize() {
        initializeModLookups();

        // Load any image plugins
        ImageIO.scanForPlugins();

        final Collection<ModInfo> mods = this.hydraulic.mods();
        final Collection<ModInfo> allMods = this.hydraulic.allMods();
        for (final ModInfo mod : allMods) {
            this.modPacks.put(mod.id(), readPack(mod));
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
        this.modelProvider = createModelProvider(this.modPacks.values(), this.vanillaPack);
        for (ModInfo mod : mods) {
            new BlockParts(this.modPacks.get(mod.id()), this.modelProvider, this.hydraulic.compat(), new PackLogListener(LOGGER)).add();
        }

        this.packConverters = new ArrayList<>(AssetConverters.converters(hydraulic.isDev()));
        this.packConverters.remove(AssetConverters.MODEL);
        this.packConverters.remove(AssetConverters.MANIFEST);
        AssetConverter<Model, BedrockModel> modelConverter = (model, context) -> {
            Key key = GeoUtil.flatKey(model.key());
            BedrockModel bedrockModel = AssetConverters.MODEL.convert(ModelSize.fit(model).toBuilder().key(key).build(), context);
            // Packs replace each other's files, so every namespace gets its own folder
            return bedrockModel == null ? null : new BedrockModel(bedrockModel.type(), key.namespace() + "/" + bedrockModel.fileName(), bedrockModel.model());
        };
        this.packConverters.add(AssetConverters.create(
                new BlockModelConverter(this.modelProvider),
                modelConverter,
                AssetConverters.MODEL
        ));
        this.packConverters.add(AssetConverters.create(
                new MultipartModelConverter(this.modelProvider),
                modelConverter,
                AssetConverters.MODEL
        ));

        Set<Class<? extends Event>> events = new HashSet<>();
        for (PackModule<?> module : ServiceLoader.load(PackModule.class)) {
            this.modules.add(module);

            GeyserApi.api().eventBus().register(this.hydraulic, module);
            // Every call reaches all modules, so an event that more than one listens to is only subscribed to once
            for (Class<? extends Event> eventClass : module.eventListeners().keySet()) {
                if (events.add(eventClass)) {
                    GeyserApi.api().eventBus().subscribe(this.hydraulic, eventClass, this::callEvents);
                }
            }

            for (ModInfo mod : mods) {
                if (shouldIgnoreMod(mod)) {
                    continue;
                }

                if (module.hasPreProcessors()) {
                    try {
                        module.preProcess0(new PackPreProcessContext(this.hydraulic, mod, module, this.modPacks.get(mod.id()), this.modelProvider, this.vanillaPack));
                    } catch (Throwable t) {
                        LOGGER.error("Failed to pre-process mod {} for module {}", mod.id(), module.getClass().getSimpleName(), t);
                    }
                }
            }
        }

        GeyserApi.api().eventBus().register(this.hydraulic, this.blockCopies);
        GeyserApi.api().eventBus().register(this.hydraulic, new PackListener(this.hydraulic, this));
    }

    /**
     * Reads the resources of a mod. Resources that can't be read are left out, so they don't stop the server.
     *
     * @param mod the mod to read the resources of
     * @return the resources, using the first root of the mod that has each of them
     */
    @NotNull
    private static ResourcePack readPack(@NotNull ModInfo mod) {
        ResourcePack pack = ResourcePack.resourcePack();
        for (Path root : mod.roots()) {
            try {
                pack.merge(MinecraftResourcePackReader.minecraft().read(NioDirectoryFileTreeReader.read(root)), MergeStrategy.mergeAndKeepFirstOnError());
            } catch (RuntimeException e) {
                LOGGER.error("Failed to read the resources of mod {}", mod.id(), e);
            }
        }
        return pack;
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

        LogListener logListener = new PackLogListener(LoggerFactory.getLogger(LOGGER.getName() + "/" + mod.id()));
        ResourcePack javaPack = this.modPacks.get(mod.id());
        Path packFolder = packPath.resolveSibling(mod.id());
        BedrockResourcePack bedrockPack = new BedrockResourcePack(packFolder);

        // PackConverter would read the resources of the mod and vanilla again for each pack, which needs a lot of memory
        for (ConverterPipeline<?, ?> pipeline : pipelines) {
            pipeline.convert(javaPack, Optional.of(this.vanillaPack), bedrockPack, mod.name(), mod.namespace(), logListener);
        }

        for (PackModule<?> module : this.modules) {
            PackPostProcessContext context = new PackPostProcessContext(this.hydraulic, mod, module, javaPack, bedrockPack, packPath, modelProvider);
            if (!module.test(context)) {
                continue;
            }

            module.postProcess0(context);
        }

        // Now export the pack
        try {
            bedrockPack.export();
            LongPaths.shorten(packFolder);
            new PackPackager().pack(new PackConverter(), packFolder, packPath, logListener);
            PathUtils.deleteDirectory(packFolder);
        } catch (IOException ex) {
            LOGGER.error("Failed to export pack for mod {}", mod.id(), ex);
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
            .forEach(id -> {
                if (!this.registerAssetOwner(this.modsToBlocks, id, id, "blockstates") && !this.blockCopies.add(id)) {
                    LOGGER.warn("Failed to find path for block state {}, skipping", id);
                }
            });

        this.modsToItems.clear();
        BuiltInRegistries.ITEM.keySet().stream()
            .filter(id -> !id.getNamespace().equals("minecraft"))
            .forEach(id -> Optional.ofNullable(BuiltInRegistries.ITEM.getValue(id).components().get(DataComponents.ITEM_MODEL))
                .ifPresentOrElse(
                    model -> {
                        if (!this.registerAssetOwner(this.modsToItems, id, model, "items")) {
                            LOGGER.warn("Failed to find path for item {}, skipping", id);
                        }
                    },
                    () -> LOGGER.warn("Failed to find item model component for item {}, skipping", id)
                ));
    }

    /**
     * Finds which mod provides the asset file for a block or item, and adds the mapping to {@code target}.
     *
     * @param target mod ID to entry map to record into
     * @param id the registry ID being looked up
     * @param assetId the asset to look for
     * @param assetType the asset directory, e.g. {@code blockstates} or {@code items}
     * @return whether a mod has the file
     */
    private boolean registerAssetOwner(Multimap<String, Identifier> target, Identifier id, Identifier assetId, String assetType) {
        final String assetPath = "assets/" + assetId.getNamespace() + "/" + assetType + "/" + assetId.getPath() + ".json";
        return this.namespacesToMods.get(id.getNamespace()).stream()
            .filter(mod -> mod.resolveFile(assetPath) != null)
            .findFirst()
            .map(mod -> target.put(mod.id(), id))
            .isPresent();
    }

    /**
     * Creates a {@link ModelStitcher.Provider} that first searches mods, then the Vanilla pack.
     *
     * @param modPacks The {@link ResourcePack}s of the mods to search through.
     * @param vanillaResourcePack The Vanilla pack.
     * @return A {@link ModelStitcher.Provider} that searches through mods and the Vanilla pack.
     */
    private static ModelStitcher.Provider createModelProvider(
        Collection<ResourcePack> modPacks,
        ResourcePack vanillaResourcePack
    ) {
        return key -> {
            for (final ResourcePack pack : modPacks) {
                final Model model = pack.model(key);
                if (model != null) {
                    return model;
                }
            }
            return vanillaResourcePack.model(key);
        };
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

    public ResourcePack getVanillaPack() {
        return vanillaPack;
    }
}
