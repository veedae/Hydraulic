package org.geysermc.hydraulic.pack;

import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.mojang.logging.LogUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.geysermc.event.PostOrder;
import org.geysermc.event.subscribe.Subscribe;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineResourcePacksEvent;
import org.geysermc.geyser.api.pack.PackCodec;
import org.geysermc.geyser.api.pack.ResourcePack;
import org.geysermc.geyser.api.pack.option.PriorityOption;
import org.geysermc.hydraulic.Constants;
import org.geysermc.hydraulic.HydraulicImpl;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.geysermc.hydraulic.storage.ModStorage;
import org.geysermc.hydraulic.util.FormatUtil;
import org.geysermc.hydraulic.util.PackUtil;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Listens for events related to packs.
 */
public class PackListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ExecutorService THREAD_POOL;

    private static volatile boolean converting;

    private final HydraulicImpl hydraulic;
    private final PackManager manager;

    static {
        THREAD_POOL = Executors.newFixedThreadPool(
            Math.max(1, Runtime.getRuntime().availableProcessors() * 3 / 8),
            new ThreadFactoryBuilder()
                .setNameFormat(Constants.MOD_NAME + " Conversion Thread #%d")
                .setUncaughtExceptionHandler((thread, throwable) -> LOGGER.error("Uncaught exception in thread {}", thread.getName(), throwable))
                .build()
        );
    }

    public PackListener(HydraulicImpl hydraulic, PackManager manager) {
        this.hydraulic = hydraulic;
        this.manager = manager;

        hydraulic.registerServerStop(server -> {
            THREAD_POOL.shutdown(); // Prevents the server from locking up on stop
        });
    }

    public static boolean isConverting() {
        return converting;
    }

    @Subscribe(postOrder = PostOrder.LATE)
    public void onLoadResourcePacks(GeyserDefineResourcePacksEvent event) {
        converting = true;
        try {
            loadResourcePacks(event);
        } finally {
            converting = false;
        }
    }

    private void loadResourcePacks(GeyserDefineResourcePacksEvent event) {
        // Go over all mods and load the pack or mark them for conversion
        Map<String, Pair<ModInfo, Path>> packsToLoad = new LinkedHashMap<>();
        for (ModInfo mod : this.hydraulic.mods()) {
            if (this.manager.shouldIgnoreMod(mod)) {
                continue;
            }

            // Ignore generated mods
            if (mod.id().startsWith("generated_")) {
                continue;
            }

            ModStorage storage = this.hydraulic.modStorage(mod);

            Path packPath = storage.pack();
            if (checkNeedsConversion(mod, packPath)) {
                packsToLoad.put(mod.id(), Pair.of(mod, packPath));
            } else {
                // We don't need to convert the pack, just register it
                LOGGER.info("Registering already converted pack for mod {}", mod.id());
                register(event, mod, packPath);
            }
        }

        if (packsToLoad.isEmpty()) {
            return;
        }

        LOGGER.info("Found {} packs to convert!", packsToLoad.size());

        long start = System.currentTimeMillis();

        Map<String, CompletableFuture<Boolean>> conversions = new LinkedHashMap<>();
        packsToLoad.forEach((id, pack) -> conversions.put(id, CompletableFuture.supplyAsync(() -> this.convert(pack.getLeft(), pack.getRight()), THREAD_POOL)));

        // Geyser's list of packs isn't made for several threads, so they are registered on this one
        conversions.forEach((id, conversion) -> {
            if (conversion.join()) {
                register(event, packsToLoad.get(id).getLeft(), packsToLoad.get(id).getRight());
            }
        });

        LOGGER.info("Converted {} packs for mods in {}", packsToLoad.size(), FormatUtil.humanReadableFormat(System.currentTimeMillis() - start));
    }

    private boolean convert(ModInfo mod, Path packPath) {
        LOGGER.info("Converting pack for mod {}", mod.id());
        try {
            return this.manager.createPack(mod, packPath);
        } catch (Throwable t) {
            LOGGER.error("Failed to convert pack for mod {}", mod.id(), t);
            return false;
        }
    }

    private static void register(GeyserDefineResourcePacksEvent event, ModInfo mod, Path packPath) {
        try {
            event.register(ResourcePack.create(PackCodec.path(packPath)), PriorityOption.NORMAL);
        } catch (RuntimeException e) {
            // One pack Geyser refuses shouldn't cost the other mods theirs
            LOGGER.error("Failed to register the pack of mod {}", mod.id(), e);
        }
    }

    /**
     * Checks if the pack needs to be converted based on the generated UUID.
     * This allows pack regeneration if the mod file or Hydraulic has changed.
     *
     * @param mod The mod to check.
     * @param packPath The path to the pack.
     * @return {@code true} if the pack needs to be converted.
     */
    private boolean checkNeedsConversion(ModInfo mod, Path packPath) {
        String packUUID = PackUtil.readPackUUID(packPath);
        return packUUID == null || !packUUID.equals(PackUtil.getPackUUID(mod).toString());
    }
}
