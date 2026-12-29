import org.geysermc.conduit.*; import org.geysermc.conduit.asm.*; import java.nio.file.*; import java.util.*;
public class RegScan {
  public static void main(String[] a) throws Exception {
    ConduitContext c = ConduitContext.load(new Path[] {Path.of(a[0])});
    for (int i = 1; i < a.length; i++) c.addContextJar(Path.of(a[i]));
    new CallScanner(c.classLoader(), (o, n, d) -> d.endsWith(";Lnet/minecraft/client/renderer/blockentity/BlockEntityRendererProvider;)V") && !n.equals("<init>"),
      m -> System.out.println(m.owner() + "." + m.name() + " " + m.args().getFirst().getClass().getSimpleName() + " " + m.args().getFirst() + " <- " + m.args().getLast())).scanAll();
  }
}
