package org.geysermc.hydraulic;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.geyser.api.event.EventRegistrar;
import org.geysermc.hydraulic.action.ModActions;
import org.geysermc.hydraulic.compat.CompatManager;
import org.geysermc.hydraulic.config.ConfigLoader;
import org.geysermc.hydraulic.config.HydraulicConfig;
import org.geysermc.hydraulic.entity.EntityRendererRegistryInfo;
import org.geysermc.hydraulic.entity.ModelLayerRegistryInfo;
import org.geysermc.hydraulic.pack.PackManager;
import org.geysermc.hydraulic.platform.HydraulicBootstrap;
import org.geysermc.hydraulic.platform.HydraulicPlatform;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.geysermc.hydraulic.storage.ModStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.configurate.ConfigurateException;

import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Main class of the Hydraulic mod.
 */
public class HydraulicImpl implements EventRegistrar {
    private static final Logger LOGGER = LoggerFactory.getLogger(Constants.MOD_NAME);

    private static HydraulicImpl instance;

    private final HydraulicPlatform platform;
    private final HydraulicBootstrap bootstrap;
    private final PackManager packManager;
    private final ModActions actions;
    private final HydraulicConfig config;

    private final Map<String, ModStorage> modStorage = new HashMap<>();

    private MinecraftServer server;
    private CompatManager compat;

    private HydraulicImpl(HydraulicPlatform platform, HydraulicBootstrap bootstrap) {
        instance = this;

        this.platform = platform;
        this.bootstrap = bootstrap;
        this.packManager = new PackManager(this);
        this.actions = new ModActions(this);
        bootstrap.registerCommands(this.actions::registerCommand);
        try {
            this.config = ConfigLoader.loadConfig(this.dataFolder(Constants.MOD_ID).resolve("config.yml").toFile());
        } catch (ConfigurateException e) {
            throw new ExceptionInInitializerError("Failed to load config: " + e.getMessage());
        }
    }

    /**
     * Called when the server is starting.
     *
     * @param server the Minecraft server instance
     */
    public void onServerStarting(@NotNull MinecraftServer server) {
        this.server = server;
        this.compat = new CompatManager(this.bootstrap);

        this.packManager.initialize();
        GeyserApi.api().eventBus().register(this, this.actions);
    }

    /**
     * Register a listener for the stop server event
     */
    public void registerServerStop(Consumer<MinecraftServer> listenerAction) {
        bootstrap.registerServerStop(listenerAction);
    }

    /**
     * Registers a listener called at the end of every server tick.
     *
     * @param listenerAction the listener
     */
    public void registerServerTick(Consumer<MinecraftServer> listenerAction) {
        bootstrap.registerServerTick(listenerAction);
    }

    /**
     * Gets all the mods loaded on this platform.
     *
     * @return the mods loaded on this platform
     */
    @NotNull
    public Collection<ModInfo> mods() {
        return this.compat.apply(this.bootstrap.mods());
    }

    /**
     * Gets all the mods loaded on this platform, including library mods
     * that don't get their own pack but whose assets may be referenced by other mods.
     *
     * @return all mods loaded on this platform, including libraries
     */
    @NotNull
    public Collection<ModInfo> allMods() {
        return this.compat.apply(this.bootstrap.allMods());
    }

    /**
     * Gets the mod with the specified name, or null if not found.
     *
     * @param modName the name of the mod to get
     * @return the mod with the specified name
     */
    @Nullable
    public ModInfo mod(@NotNull String modName) {
        return this.bootstrap.mod(modName);
    }

    /**
     * Gets the fixes for what can't be converted automatically.
     *
     * @return the compat manager
     */
    @NotNull
    public CompatManager compat() {
        return this.compat;
    }

    /**
     * Gets the Minecraft server instance.
     *
     * @return the Minecraft server instance
     */
    @NotNull
    public MinecraftServer server() {
        return this.server;
    }

    /**
     * Gets the data folder directory of this platform.
     *
     * @return the data folder directory
     */
    @NotNull
    public Path dataFolder(@NotNull String modId) {
        return this.bootstrap.dataFolder(modId);
    }

    /**
     * Gets the mod storage for the specified mod.
     *
     * @param mod the mod
     * @return the mod storage
     */
    @NotNull
    public ModStorage modStorage(@NotNull ModInfo mod) {
        return this.modStorage.computeIfAbsent(mod.id(), e -> ModStorage.load(mod));
    }

    /**
     * Gets the jar every loaded mod was read from, including libraries left out of {@link #mods()}.
     *
     * @return the jars on disk of every loaded mod
     */
    @NotNull
    public Collection<Path> modJars() {
        return this.bootstrap.modJars();
    }

    /**
     * Gets the payloads mods accept from their Java clients.
     *
     * @return the codecs of the payloads, by the payload's ID
     */
    @NotNull
    public Map<Identifier, StreamCodec<? super RegistryFriendlyByteBuf, ? extends CustomPacketPayload>> serverboundPayloads() {
        return this.bootstrap.serverboundPayloads();
    }

    /**
     * Gets the title of the menu a payload opens, for menus that need more data than vanilla's own packet has.
     *
     * @param payload the payload the server is sending
     * @return the title, or {@code null} if the payload doesn't open a menu
     */
    @Nullable
    public Component menuTitle(@NotNull CustomPacketPayload payload) {
        return this.bootstrap.menuTitle(payload);
    }

    /**
     * Gets the {@link ModelLayerRegistryInfo} for capturing model layer registrations.
     *
     * @return the model layer registry info for capturing model layer registrations
     */
    public ModelLayerRegistryInfo modelLayerInfo() {
        return this.bootstrap.modelLayerInfo();
    }

    /**
     * Gets the {@link EntityRendererRegistryInfo} for capturing renderer registrations.
     *
     * @return the renderer registry info for capturing renderer registrations
     */
    public EntityRendererRegistryInfo entityRendererInfo() {
        return this.bootstrap.entityRendererInfo();
    }

    /**
     * Loads Hydraulic.
     *
     * @param platform the platform Hydraulic is running on
     * @param bootstrap the Hydraulic platform bootstrap
     * @return the loaded Hydraulic instance
     */
    @NotNull
    public static HydraulicImpl load(@NotNull HydraulicPlatform platform, @NotNull HydraulicBootstrap bootstrap) {
        if (instance != null) {
            throw new IllegalStateException("Singleton HydraulicImpl has already been loaded!");
        }

        return new HydraulicImpl(platform, bootstrap);
    }

    /**
     * Gets the Hydraulic instance.
     *
     * @return the Hydraulic instance
     */
    @NotNull
    public static HydraulicImpl instance() {
        if (instance == null) {
            throw new IllegalStateException(Constants.MOD_NAME + " has not been loaded!");
        }

        return instance;
    }

    public PackManager getPackManager() {
        return packManager;
    }

    public boolean isDev() {
        return this.bootstrap.isDev();
    }

    public HydraulicConfig getConfig() {
        return config;
    }
}
