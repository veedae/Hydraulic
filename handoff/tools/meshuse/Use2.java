import java.lang.classfile.*; import java.lang.classfile.instruction.*; import java.nio.file.*; import java.util.*; import java.util.jar.*; import java.io.*;
public class Use2 {
  public static void main(String[] a) throws Exception {
    Map<String,Set<String>> uses = new TreeMap<>();
    try (var s = Files.list(Path.of(a[0]))) { for (Path p : (Iterable<Path>) s::iterator) scan(Files.readAllBytes(p), p.getFileName().toString(), uses); }
    uses.forEach((k,v)->System.out.println(v.size()+" "+k+" "+v.stream().limit(3).toList()));
  }
  static void scan(byte[] jar, String name, Map<String,Set<String>> uses) throws Exception {
    try (JarInputStream in = new JarInputStream(new ByteArrayInputStream(jar), false)) { JarEntry e;
      while ((e = in.getNextJarEntry()) != null) {
        if (e.getName().endsWith(".jar")) { scan(in.readAllBytes(), name, uses); continue; }
        if (!e.getName().endsWith(".class")) continue;
        byte[] b = in.readAllBytes();
        try { ClassModel m = ClassFile.of().parse(b);
          for (MethodModel mm : m.methods()) mm.code().ifPresent(c -> c.forEach(x -> { if (x instanceof InvokeInstruction i) {
            String o = i.owner().asInternalName(), d = i.type().stringValue();
            if (o.endsWith("geom/builders/PartDefinition") && !i.name().stringValue().equals("addOrReplaceChild") || o.endsWith("CubeListBuilder") || o.endsWith("geom/PartPose") || o.endsWith("CubeDeformation") || o.endsWith("MeshTransformer") || d.contains("PartDefinition;") && d.endsWith("V"))
              uses.computeIfAbsent(o.substring(o.lastIndexOf(47)+1)+"."+i.name().stringValue()+d.replace("net/minecraft/client/model/geom/builders/",""), k->new TreeSet<>()).add(name+"!"+m.thisClass().asInternalName()); } }));
        } catch (Exception ex) {}
      } } catch (IOException ex) {}
  }
}
