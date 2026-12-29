package org.geysermc.hydraulic.entity.conduit;

import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.Value;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LambdaCallsTest {
    @TempDir
    private Path directory;

    @Test
    void entersMethodsOfInterfacesImplementedWithLambdas() throws IOException {
        Value returned = LambdaCalls.follow(new Value.Field(name(Layers.class), "CRITTER"), this.context());
        assertEquals(new Value.Constructed(name(Layer.class), List.of(Value.literal("example"), Value.literal("critter"))), returned);
    }

    @Test
    void ignoresOtherValues() throws IOException {
        assertNull(LambdaCalls.follow(Value.literal("critter"), this.context()));
    }

    // A mod with the classes below
    private ConduitContext context() throws IOException {
        Path jar = this.directory.resolve("mod.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
            for (Class<?> type : List.of(Layer.class, LayerFactory.class, Layers.class)) {
                String file = name(type) + ".class";
                out.putNextEntry(new JarEntry(file));
                try (InputStream in = type.getClassLoader().getResourceAsStream(file)) {
                    in.transferTo(out);
                }
            }
        }

        return ConduitContext.load(jar);
    }

    private static String name(Class<?> type) {
        return type.getName().replace('.', '/');
    }

    record Layer(String mod, String path) {
    }

    interface LayerFactory {
        static LayerFactory from(String mod) {
            return () -> mod;
        }

        String mod();

        default Layer create(String path) {
            return new Layer(this.mod(), path);
        }
    }

    static final class Layers {
        static final LayerFactory FACTORY = LayerFactory.from("example");
        static final Layer CRITTER = FACTORY.create("critter");
    }
}
