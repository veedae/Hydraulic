import java.io.InputStream;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.jar.*;
import org.geysermc.conduit.*;
import org.geysermc.conduit.asm.*;
import org.geysermc.conduit.shaded.org.objectweb.asm.ClassReader;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.*;

/** Compare <folder> <limit ms>: compares Conduit's forwarder test with one that checks the method's own calls first. */
public class Compare {
    static final Opaque EVERYTHING = Opaque.of("/");
    static boolean forwards(Summary s, boolean own) {
        return s != null && s.invocations().stream().anyMatch(i -> i.call() instanceof Value.InstanceCall c && c.receiver() instanceof Value.InstanceField f && f.receiver() instanceof Value.This);
    }
    static final Map<String, Boolean> FUNCTIONAL = new HashMap<>();
    static boolean callsLambda(ConduitClassLoader loader, MethodNode m) {
        Set<String> held = new HashSet<>();
        for (AbstractInsnNode i : m.instructions) {
            if (i instanceof FieldInsnNode f && f.getOpcode() == 180 && f.getPrevious() instanceof VarInsnNode v && v.var == 0) held.add(f.desc);
            if (i instanceof MethodInsnNode c && c.getOpcode() == 185 && c.desc.endsWith(")V") && held.contains("L" + c.owner + ";") && FUNCTIONAL.computeIfAbsent(c.owner, o -> functional(loader, o))) return true;
        }
        return false;
    }
    static boolean functional(ConduitClassLoader loader, String owner) {
        if (owner.startsWith("java/util/function/") || owner.equals("java/lang/Runnable")) return true;
        var url = loader.findResource(owner + ".class"); if (url == null) return false;
        ClassNode node = new ClassNode(); try (InputStream in = url.openStream()) { new ClassReader(in).accept(node, 7); } catch (Exception e) { return false; }
        return node.methods.stream().filter(x -> (x.access & 1024) != 0).count() == 1;
    }
    static ConduitClassLoader L; static final boolean MISSES = Boolean.getBoolean("misses");
    static String calls(Summary s) {
        StringBuilder b = new StringBuilder(); if (s != null) for (var i : s.invocations()) if (i.call() instanceof Value.InstanceCall c && c.receiver() instanceof Value.InstanceField f && f.receiver() instanceof Value.This && functional(L, c.className().replace('.', '/'))) b.append(c.className()).append('#').append(c.methodName()).append(' ').append(c.args()).append("; ");
        return b.length() > 1500 ? b.substring(0, 1500) : b.toString();
    }
    static Object[] timed(Callable<Object> c, long limit) throws Exception {
        Object[] r = {null, 0L}; long t = System.nanoTime();
        Thread th = new Thread(null, () -> { try { r[0] = c.call(); } catch (Throwable x) { r[0] = x.toString(); } }, "x", 1 << 26); th.setDaemon(true); th.start(); th.join(limit);
        return new Object[]{r[0], (System.nanoTime() - t) / 1000000};
    }
    public static void main(String[] a) throws Exception {
        java.lang.reflect.Method test = CallScanner.class.getDeclaredMethod("readsFieldAndCallsInterface", MethodNode.class); test.setAccessible(true);
        long limit = Long.parseLong(a[1]); Opaque all = new Opaque(Set.of(), Set.of("")); int n = 0, slowOld = 0, slowNew = 0, lost = 0, yes = 0, passed = 0; long tn = 0, td = 0; int any = 0;
        List<Path> jars = new ArrayList<>(); if (Files.isDirectory(Path.of(a[0]))) try (var s = Files.list(Path.of(a[0]))) { s.filter(Files::isRegularFile).sorted().forEach(jars::add); } else jars.add(Path.of(a[0]));
        for (Path jar : jars) {
            ConduitContext context; try { context = ConduitContext.load(jar); } catch (Throwable t) { continue; }
            try { context.addNestedJars(jar, "META-INF/jars"); } catch (Throwable ignored) {}
            ConduitClassLoader loader = context.classLoader(); L = loader; FUNCTIONAL.clear();
            try (JarFile f = new JarFile(jar.toFile())) {
                for (JarEntry e : Collections.list(f.entries())) {
                    if (!e.getName().endsWith(".class")) continue;
                    ClassNode node = new ClassNode(); try (InputStream in = f.getInputStream(e)) { new ClassReader(in).accept(node, 4); } catch (Throwable t) { continue; }
                    for (MethodNode m : node.methods) {
                        if (!(boolean) test.invoke(null, m)) continue;
                        any++; boolean kept = callsLambda(loader, m); if (!kept && !MISSES) continue; if (!kept) { Object[] old = timed(() -> calls(new Summarizer(loader, Opaque.NONE).summarize(node.name, m.name, m.desc)), 100); if (old[0] instanceof String z && !z.isEmpty()) System.out.println("MISSED " + node.name + "." + m.name + m.desc + " " + z); continue; }
                        n++; String id = jar.getFileName().toString().substring(0, Math.min(8, jar.getFileName().toString().length())) + " " + node.name + "." + m.name + m.desc;
                        Object[] own = timed(() -> calls(new Summarizer(loader, all).summarize(node.name, m.name, m.desc)), limit);
                        Object[] old = timed(() -> calls(new Summarizer(loader, Opaque.NONE).summarize(node.name, m.name, m.desc)), limit);
                        tn += (long) own[1]; td += (long) old[1]; boolean o = own[0] instanceof String x && !x.isEmpty(), d = old[0] instanceof String y && !y.isEmpty(); if (o) passed++; if (d) yes++;
                        if (old[0] == null) { slowOld++; if (o) slowNew++; System.out.println("SLOW size=" + m.instructions.size() + " own=" + o + " " + id); }
                        if (own[0] == null || (long) own[1] > 200) System.out.println("OWNSLOW size=" + m.instructions.size() + " " + own[1] + " " + id);
                        if (d && !o) { lost++; System.out.println("LOST " + id + " " + old[0]); }
                        if (d && o && !own[0].equals(old[0])) System.out.println("DIFF " + id + "\n   own  " + own[0] + "\n   deep " + old[0]);
                    }
                }
            } catch (Throwable t) { System.out.println("jar " + jar + " " + t); }
        }
        System.out.println("methods " + n + ", old forwards " + yes + ", pass own " + passed + ", old slow " + slowOld + ", still slow " + slowNew + ", lost " + lost + ", own check ms " + tn + ", deep ms " + td + ", before filter " + any); System.exit(0);
    }
}
