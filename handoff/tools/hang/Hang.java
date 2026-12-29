import java.io.InputStream;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.jar.*;
import org.geysermc.conduit.*;
import org.geysermc.conduit.asm.*;
import org.geysermc.conduit.shaded.org.objectweb.asm.ClassReader;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.*;

/** Hang <jar> <limit ms>: times summarising every method Conduit would test for being a forwarder. */
public class Hang {
    public static void main(String[] a) throws Exception {
        Path jar = Path.of(a[0]); long limit = Long.parseLong(a[1]);
        ConduitContext context = ConduitContext.load(jar);
        try { context.addNestedJars(jar, "META-INF/jars"); } catch (Throwable ignored) {}
        ConduitClassLoader loader = context.classLoader();
        java.lang.reflect.Method test = CallScanner.class.getDeclaredMethod("readsFieldAndCallsInterface", MethodNode.class); test.setAccessible(true);
        java.lang.reflect.Field steps = Summarizer.class.getDeclaredField("steps"); steps.setAccessible(true);
        List<String[]> rows = new ArrayList<>(); int tested = 0;
        try (JarFile f = new JarFile(jar.toFile())) {
            for (JarEntry e : Collections.list(f.entries())) {
                if (!e.getName().endsWith(".class")) continue;
                ClassNode node = new ClassNode(); try (InputStream in = f.getInputStream(e)) { new ClassReader(in).accept(node, 4); }
                for (MethodNode m : node.methods) {
                    if (!(boolean) test.invoke(null, m)) continue;
                    tested++; Summarizer s = new Summarizer(loader, Opaque.NONE); long t = System.nanoTime(); String[] end = {"timeout"};
                    Thread th = new Thread(() -> { try { Summary r = s.summarize(node.name, m.name, m.desc); end[0] = r == null ? "null" : "ok"; } catch (Throwable x) { end[0] = x.toString(); } });
                    th.setDaemon(true); th.start(); th.join(limit); long ms = (System.nanoTime() - t) / 1000000;
                    if (th.isAlive()) th.setPriority(1);
                    if (ms > 200) rows.add(new String[]{ms + "", steps.getInt(s) + "", end[0], node.name + "." + m.name + m.desc});
                }
            }
        }
        System.out.println("tested " + tested); rows.sort((x, y) -> Long.compare(Long.parseLong(y[0]), Long.parseLong(x[0])));
        for (String[] r : rows) System.out.println(String.join("  ", r)); System.exit(0);
    }
}
