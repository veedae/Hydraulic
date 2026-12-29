import org.geysermc.conduit.*; import org.geysermc.conduit.asm.*; import java.nio.file.*;
import org.geysermc.hydraulic.entity.conduit.ModelLayerLocation;
public class LayScan {
  public static void main(String[] a) throws Exception {
    ConduitContext c = ConduitContext.load(new Path[] {Path.of(a[0])});
    for (int i = 1; i < a.length; i++) { if (a[i].equals(a[0])) continue; c.addContextJar(Path.of(a[i])); }
    int[] n = {0};
    new CallScanner(c.classLoader(), (o, m, d) -> d.startsWith("(Lnet/minecraft/client/model/geom/ModelLayerLocation;L") && d.endsWith(")V") && !m.equals("<init>"),
      m -> { if (n[0]++ > 4) return; Value v = m.args().get(m.args().size() - 2); ModelLayerLocation l = Conduits.as(v, ModelLayerLocation.class, c);
        System.out.println(m.owner() + "." + m.name() + "\n  " + v + "\n  -> " + (l == null ? null : l.model() == null ? "no model " + l.layer() : l.model().namespace() + ":" + l.model().path() + "#" + l.layer())); }).scanAll();
    System.out.println(n[0]);
  }
}
