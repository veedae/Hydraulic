package org.geysermc.hydraulic.pack;

import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Renames the files of a pack that have a longer path than some devices can load.
 */
final class LongPaths {
    // Bedrock allows less than 80 characters with the extension, of which .json is the longest
    private static final int MAX_LENGTH = 79 - ".json".length();
    // Files refer to each other with or without the extension
    private static final Pattern REFERENCE = Pattern.compile("\"(\\w+/[^\"]+?)(\\.png)?\"");

    private LongPaths() {
    }

    /**
     * Shortens the paths of a pack.
     *
     * @param pack the folder of the pack
     */
    static void shorten(@NotNull Path pack) throws IOException {
        Map<String, String> renamed = new HashMap<>();
        for (Path file : files(pack)) {
            String path = pack.relativize(file).toString().replace('\\', '/');
            int extension = path.lastIndexOf('.');
            if (extension > MAX_LENGTH) {
                String shortened = renamed.computeIfAbsent(path.substring(0, extension), LongPaths::shortened);
                Files.move(file, pack.resolve(shortened + path.substring(extension)));
            }
        }

        if (renamed.isEmpty()) {
            return;
        }
        for (Path file : files(pack)) {
            if (file.toString().endsWith(".json")) {
                String content = Files.readString(file);
                String updated = REFERENCE.matcher(content).replaceAll(reference -> Matcher.quoteReplacement(
                        renamed.containsKey(reference.group(1)) ? reference.group().replace(reference.group(1), renamed.get(reference.group(1))) : reference.group()));
                if (!updated.equals(content)) {
                    Files.writeString(file, updated);
                }
            }
        }
    }

    // Keeps the first folders, as they tell Bedrock what a file is for
    private static String shortened(String path) {
        int folder = path.indexOf('/', path.indexOf('/') + 1);
        return path.substring(0, folder + 1) + UUID.nameUUIDFromBytes(path.getBytes(StandardCharsets.UTF_8));
    }

    private static List<Path> files(Path pack) throws IOException {
        try (Stream<Path> files = Files.walk(pack)) {
            return files.filter(Files::isRegularFile).toList();
        }
    }
}
