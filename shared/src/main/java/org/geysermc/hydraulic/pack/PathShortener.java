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
 * Renames the files of a pack that have a long path, as some devices can't load those.
 */
public final class PathShortener {
    // The path has to be shorter than this
    private static final int MAX_LENGTH = 80;
    // Files are referenced by their path, and most of the time without the extension
    private static final Pattern REFERENCE = Pattern.compile("\"((?:textures|sounds)/[^\"]+)\"");

    /**
     * Renames every file with a long path, and changes the references to them.
     *
     * @param pack the directory of the pack
     * @throws IOException if a file can't be renamed or changed
     */
    public static void shorten(@NotNull Path pack) throws IOException {
        List<Path> files;
        try (Stream<Path> walker = Files.walk(pack)) {
            files = walker.filter(Files::isRegularFile).toList();
        }

        Map<String, String> renamed = new HashMap<>();
        for (Path file : files) {
            String path = path(pack, file);
            if (path.length() >= MAX_LENGTH) {
                String shortened = shorten(path);
                Files.move(file, pack.resolve(shortened));
                renamed.put(path, shortened);
                renamed.put(withoutExtension(path), withoutExtension(shortened));
            }
        }

        if (renamed.isEmpty()) {
            return;
        }

        for (Path file : files) {
            if (file.toString().endsWith(".json")) {
                Path current = pack.resolve(renamed.getOrDefault(path(pack, file), path(pack, file)));
                String content = Files.readString(current);
                String updated = REFERENCE.matcher(content).replaceAll(reference ->
                        Matcher.quoteReplacement("\"" + renamed.getOrDefault(reference.group(1), reference.group(1)) + "\""));
                if (!updated.equals(content)) {
                    Files.writeString(current, updated);
                }
            }
        }
    }

    /**
     * Shortens a path. The first two directories stay the same, as those decide what Bedrock uses a file for.
     */
    private static String shorten(String path) {
        String[] parts = path.split("/", 3);
        String directory = parts.length < 3 ? parts[0] : parts[0] + "/" + parts[1];
        UUID name = UUID.nameUUIDFromBytes(path.getBytes(StandardCharsets.UTF_8));
        return directory + "/" + name + path.substring(withoutExtension(path).length());
    }

    private static String withoutExtension(String path) {
        int extension = path.lastIndexOf('.');
        return extension <= path.lastIndexOf('/') ? path : path.substring(0, extension);
    }

    private static String path(Path pack, Path file) {
        return pack.relativize(file).toString().replace('\\', '/');
    }
}
