import org.geysermc.conduit.*;
import java.nio.file.*;
public class Summ {
    public static void main(String[] a) throws Exception {
        ConduitContext c = ConduitContext.load(Path.of(a[0]));
        for (int i = 3; i < a.length; i++) c.addContextJar(Path.of(a[i]));
        VirtualMachine vm = VirtualMachineFactory.create(c).await();
        for (String m : a[1].split(",")) { Summary s = vm.summarize(m, a[2], null);
            System.out.println("## " + m); if (s == null) { System.out.println("null"); continue; }
            s.assignments().stream().limit(12).forEach(x -> System.out.println("A " + x)); s.invocations().stream().limit(40).forEach(x -> System.out.println("I " + x)); }
    }
}
