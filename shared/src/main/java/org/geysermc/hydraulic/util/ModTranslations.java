package org.geysermc.hydraulic.util;

import com.google.gson.JsonObject;
import org.geysermc.hydraulic.Constants;
import org.geysermc.hydraulic.HydraulicImpl;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * The translations mods come with, for text the server sends to Bedrock players.
 */
public final class ModTranslations {
    private static final Logger LOGGER = LoggerFactory.getLogger(Constants.MOD_NAME);
    private static final String DEFAULT_LOCALE = "en_us";
    // Players can send anything as theirs
    private static final Pattern LOCALE = Pattern.compile("[a-z]{2,3}_[a-z]{2,4}");

    private static final Map<String, Map<String, String>> LANGUAGES = new ConcurrentHashMap<>();

    private ModTranslations() {
    }

    /**
     * Translates text of a mod.
     *
     * @param key the translation key
     * @param locale the locale to translate it to, falling back to American English
     * @return the translation, or null if no mod has one
     */
    @Nullable
    public static String get(@NotNull String key, @NotNull String locale) {
        String translation = language(locale.toLowerCase(Locale.ROOT)).get(key);
        return translation == null ? language(DEFAULT_LOCALE).get(key) : translation;
    }

    private static Map<String, String> language(@NotNull String locale) {
        return LOCALE.matcher(locale).matches()
                ? LANGUAGES.computeIfAbsent(locale, _ -> read(HydraulicImpl.instance().mods(), locale))
                : Map.of();
    }

    /**
     * Reads the translations of mods.
     *
     * @param mods the mods
     * @param locale the locale to read
     * @return the translations by key
     */
    @NotNull
    static Map<String, String> read(@NotNull Collection<ModInfo> mods, @NotNull String locale) {
        Map<String, String> translations = new HashMap<>();
        for (ModInfo mod : mods) {
            for (Path root : mod.roots()) {
                Path assets = root.resolve("assets");
                if (!Files.isDirectory(assets)) {
                    continue;
                }

                try (DirectoryStream<Path> namespaces = Files.newDirectoryStream(assets)) {
                    for (Path namespace : namespaces) {
                        Path file = namespace.resolve("lang").resolve(locale + ".json");
                        if (Files.isRegularFile(file)) {
                            read(mod, file, translations);
                        }
                    }
                } catch (IOException | RuntimeException e) {
                    LOGGER.warn("Could not read the {} translations of mod {}", locale, mod.id(), e);
                }
            }
        }
        return translations;
    }

    private static void read(@NotNull ModInfo mod, @NotNull Path file, @NotNull Map<String, String> translations) {
        try (Reader reader = IOUtil.reader(file)) {
            JsonObject language = Constants.GSON.fromJson(reader, JsonObject.class);
            if (language == null) {
                return; // The file is empty
            }

            language.asMap().forEach((key, translation) -> {
                // NeoForge allows formatted text as well
                if (translation.isJsonPrimitive()) {
                    translations.put(key, translation.getAsString());
                }
            });
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not read the translations in {} of mod {}", file, mod.id(), e);
        }
    }
}
