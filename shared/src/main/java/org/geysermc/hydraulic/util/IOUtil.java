package org.geysermc.hydraulic.util;

import org.apache.commons.io.function.IOFunction;
import org.jetbrains.annotations.NotNull;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;

public class IOUtil {
    /**
     * Opens a text file of a mod. Like the game, this replaces what isn't valid UTF-8 instead of
     * failing, as mods can have e.g. a comment or an author's name in another encoding.
     *
     * @param file the file
     * @return the reader
     * @throws IOException if the file can't be opened
     */
    @NotNull
    public static BufferedReader reader(@NotNull Path file) throws IOException {
        return new BufferedReader(new InputStreamReader(Files.newInputStream(file), StandardCharsets.UTF_8));
    }

    public static <T, R> Function<T, R> uncheckFunction(IOFunction<T, R> function) {
        return t -> {
            try {
                return function.apply(t);
            } catch (IOException e) {
                throw rethrow(e);
            }
        };
    }

    @SuppressWarnings("unchecked")
    public static <T extends Throwable> T rethrow(IOException exception) throws T {
        throw (T)exception;
    }
}
