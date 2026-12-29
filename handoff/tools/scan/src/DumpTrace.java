import org.geysermc.conduit.*;
import java.nio.file.*;
import java.util.*;
public class DumpTrace {
    public static void main(String[] a) throws Exception {
        ConduitContext context = ConduitContext.load(Path.of(a[0]));
        VirtualMachine vm = VirtualMachineFactory.create(context).await().opaque("net.minecraft.util.Mth","net.minecraft.client.model.geom.","net.minecraft.client.animation.","net.minecraft.client.model.Model","net.minecraft.client.model.EntityModel");
        List<Value> args = new ArrayList<>(); for (int i = 3; i < a.length; i++) args.add(a[i].equals("p") ? new Value.Parameter(0) : Value.literal(a[i]));
        Trace t = vm.trace(a[1], a[2], args);
        System.out.println("returned " + cut(t.returned())); for (var c : t.calls()) System.out.println("  " + cut(c));
        Summary s = vm.summarize(a[1], a[2], null); System.out.println("summary " + cut(s.returned())); for (var c : s.invocations()) System.out.println("  " + cut(c.call()));
        System.exit(0);
    }
    static String cut(Object o) { String s = String.valueOf(o); return s.length() > 260 ? s.substring(0, 260) + "…" : s; }
}
