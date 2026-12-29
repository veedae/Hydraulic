package org.geysermc.hydraulic.entity;

import org.geysermc.conduit.ConduitContext;
import org.slf4j.helpers.FormattingTuple;
import org.slf4j.helpers.MessageFormatter;
import org.slf4j.Logger;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Scans every jar in a folder and prints what the entity scanner logs. */
public final class ScanMods {
    public static void main(String[] args) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion(); net.minecraft.server.Bootstrap.bootStrap();
        List<Path> jars = new ArrayList<>(); try (var s = Files.list(Path.of(args[0]))) { s.filter(Files::isRegularFile).sorted().forEach(jars::add); }
        String only = args.length > 1 ? args[1] : null;
        ExecutorService pool = Executors.newFixedThreadPool(4); List<Future<String>> out = new ArrayList<>();
        for (Path jar : jars) out.add(pool.submit(() -> scan(jar, jars, only)));
        for (Future<String> f : out) { String s = f.get(); if (!s.isEmpty()) System.out.print(s); }
        pool.shutdown(); System.exit(0);
    }
    private static String scan(Path jar, List<Path> all, String only) {
        StringBuilder log = new StringBuilder(); String[] name = {jar.getFileName().toString()}; boolean neo = false;
        try (var fs = FileSystems.newFileSystem(jar)) {
            boolean renderers = false;
            try (var w = Files.walk(fs.getPath("/"))) { renderers = w.anyMatch(p -> p.toString().endsWith(".class")); }
            if (Files.exists(fs.getPath("/fabric.mod.json"))) { var m = java.util.regex.Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"").matcher(Files.readString(fs.getPath("/fabric.mod.json"))); if (m.find()) name[0] = m.group(1); }
            else neo = true;
            if (!renderers) return "";
        } catch (Exception e) { return ""; }
        if (only != null && !name[0].matches(only)) return "";
        Logger logger = (Logger) Proxy.newProxyInstance(ScanMods.class.getClassLoader(), new Class<?>[]{Logger.class}, (p, m, a) -> {
            if (m.getName().startsWith("is")) return true;
            if (a == null || a.length == 0 || !(a[0] instanceof String f)) return null;
            Object[] params = a.length == 2 && a[1] instanceof Object[] arr ? arr : Arrays.copyOfRange(a, 1, a.length);
            FormattingTuple t = MessageFormatter.arrayFormat(f, params);
            synchronized (log) { log.append(name[0]).append(" | ").append(m.getName()).append(" | ").append(t.getMessage()); if (t.getThrowable() != null) log.append(" !! ").append(t.getThrowable()).append(" at ").append(t.getThrowable().getStackTrace().length > 0 ? t.getThrowable().getStackTrace()[0] : ""); log.append('\n'); }
            return null;
        });
        ConduitContext context = ConduitContext.load(jar);
        try { context.addNestedJars(jar, "META-INF/jars"); } catch (Throwable ignored) {}
        try (var loader = context.classLoader()) {
            for (Path lib : all) if (!lib.equals(jar)) context.addContextJar(lib);
            List<CustomEntity> found = new EntityScanner(context, logger, List.of(jar)).scan(TestRegistries.LAYERS, neo ? new EntityRendererRegistryInfo(NeoRenderers.class, () -> NeoRenderers.CAPTURE) : TestRegistries.RENDERERS);
            for (CustomEntity e : found) log.append(name[0]).append(" | FOUND | ").append(e.id()).append(" textures=").append(e.textures().size()).append(" parts=").append(e.model().parts().size()).append(" animated=").append(e.animation() != null).append('\n');
        } catch (Throwable t) { log.append(name[0]).append(" | FAILED | ").append(t).append('\n'); }
        return log.toString();
    }
    @org.geysermc.conduit.Intercept("net.neoforged.neoforge.client.event.EntityRenderersEvent$RegisterRenderers")
    public static class NeoRenderers {
        @org.geysermc.conduit.Intercept.Capture public static org.geysermc.conduit.CaptureChannel<org.geysermc.hydraulic.entity.conduit.EntityRendererRegistration> CAPTURE;
        public static void registerEntityRenderer(org.geysermc.conduit.Value event, org.geysermc.conduit.Value type, java.util.function.Supplier<org.geysermc.conduit.Trace> provider) { CAPTURE.emit(new org.geysermc.hydraulic.entity.conduit.EntityRendererRegistration(type, provider)); }
    }
}
