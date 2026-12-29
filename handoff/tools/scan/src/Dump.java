import org.geysermc.conduit.*;
import java.nio.file.*;
import java.util.*;
public class Dump {
    static final String[] OPAQUE = {"net.minecraft.util.","net.minecraft.world.","net.minecraft.core.","net.minecraft.resources.","net.minecraft.client.model.","net.minecraft.client.animation.","com."};
    public static void main(String[] a) throws Exception {
        ConduitContext context = ConduitContext.load(Path.of(a[0]));
        VirtualMachine vm = VirtualMachineFactory.create(context).await().opaque(OPAQUE);
        for (int i = 2; i < a.length; i++) {
            System.out.println("== " + a[i] + "." + a[1]);
            Summary s = vm.summarize(a[i].contains("/") ? a[i] : "net/minecraft/client/renderer/entity/" + a[i], a[1].split(":")[0], a[1].contains(":") ? a[1].split(":")[1] : null);
            if (s == null) { System.out.println("null"); continue; }
            System.out.println("returned " + cut(s.returned()));
            for (var x : s.assignments()) System.out.println("  set " + cut(x.target()) + "." + x.field() + " = " + cut(x.value()));
            for (var x : s.invocations()) System.out.println("  call [" + cut(x.condition()) + "] " + cut(x.call()));
        }
        System.exit(0);
    }
    static String cut(Object o) { String s = String.valueOf(o); return s.length() > 330 ? s.substring(0, 330) + "…" : s; }
}
