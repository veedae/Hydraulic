import java.io.*; import java.nio.file.*; import java.util.*; import java.util.zip.*;
import org.objectweb.asm.*;
public class Regs {
  static Map<String, Set<String>> found = new TreeMap<>();
  public static void main(String[] a) throws Exception {
    for (String d : a) try (var s = Files.walk(Path.of(d))) { for (Path p : s.filter(x -> x.toString().endsWith(".jar")).toList()) try { jar(p.getFileName().toString(), Files.newInputStream(p)); } catch (ZipException x) { System.out.println("0 bad " + p.getFileName()); } }
    found.entrySet().stream().sorted((x, y) -> y.getValue().size() - x.getValue().size()).forEach(e -> System.out.println(e.getValue().size() + " " + e.getKey() + " " + e.getValue().stream().limit(4).toList()));
  }
  static void jar(String name, InputStream in) throws Exception {
    try (ZipInputStream z = new ZipInputStream(in)) { ZipEntry e; while ((e = z.getNextEntry()) != null) {
      if (e.getName().endsWith(".jar")) jar(e.getName().substring(e.getName().lastIndexOf('/') + 1), new ByteArrayInputStream(z.readAllBytes()));
      else if (e.getName().endsWith(".class")) { try { new ClassReader(z.readAllBytes()).accept(new ClassVisitor(Opcodes.ASM9) {
        public MethodVisitor visitMethod(int x, String mn, String md, String s, String[] ex) { return new MethodVisitor(Opcodes.ASM9) {
          public void visitMethodInsn(int op, String o, String n, String d, boolean i) {
            if (d.contains("BlockEntityRendererProvider;)")) found.computeIfAbsent("BLOCK " + o + "." + n + d, k -> new TreeSet<>()).add(name);
            else if (d.contains("/EntityRendererProvider;)")) found.computeIfAbsent("ENTITY " + o + "." + n + d, k -> new TreeSet<>()).add(name);
            else if (d.contains("ModelLayerLocation;") && !d.startsWith("(Lnet/minecraft/client/model/geom/ModelLayerLocation;)") && !n.equals("<init>")) found.computeIfAbsent("LAYER " + o + "." + n + d, k -> new TreeSet<>()).add(name);
          } }; } }, 0); } catch (RuntimeException x) {} } } }
  }
}
