package org.geysermc.hydraulic.entity.conduit;

import org.geysermc.conduit.shaded.org.objectweb.asm.ClassReader;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.ClassNode;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.MethodNode;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeldLambdasTest {
    @Test
    void findsMethodsThatPassThingsToLambdas() {
        assertTrue(callsLambda("registerWithJava"));
        assertTrue(callsLambda("registerWithOwnInterface"));
        assertTrue(callsLambda("registerWithInheritedMethod"));
    }

    @Test
    void leavesOutEverythingElse() {
        assertFalse(callsLambda("useLargerInterface"));
        assertFalse(callsLambda("onlyAskForValue"));
        assertFalse(callsLambda("useArgument"));
    }

    private static boolean callsLambda(String name) {
        MethodNode method = read(Helper.class.getName()).methods.stream().filter(node -> node.name.equals(name)).findFirst().orElseThrow();
        return HeldLambdas.areCalledBy(method, owner -> owner.startsWith("java/") ? null : read(owner));
    }

    private static ClassNode read(String name) {
        ClassNode node = new ClassNode();
        try (InputStream in = HeldLambdasTest.class.getResourceAsStream("/" + name.replace('.', '/') + ".class")) {
            new ClassReader(in).accept(node, ClassReader.SKIP_FRAMES);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return node;
    }

    private interface Registrar {
        void register(String name, Object value);
    }

    private interface NamedRegistrar extends Registrar {
        default String name() {
            return "named";
        }
    }

    private interface Parser {
        void begin();

        void end();
    }

    private record Helper(BiConsumer<String, Object> consumer, Registrar registrar, NamedRegistrar named, Parser parser, Supplier<String> supplier, List<Object> values) {
        void registerWithJava(String name, Object value) {
            this.consumer.accept(name, value);
        }

        void registerWithOwnInterface(String name, Object value) {
            this.registrar.register(name, value);
        }

        void registerWithInheritedMethod(String name, Object value) {
            this.named.register(name, value);
        }

        void useLargerInterface() {
            this.parser.begin();
            this.values.clear();
        }

        String onlyAskForValue() {
            return this.supplier.get();
        }

        void useArgument(Runnable action) {
            this.values.clear();
            action.run();
        }
    }
}
