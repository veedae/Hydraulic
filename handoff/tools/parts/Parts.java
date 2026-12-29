import org.geysermc.conduit.*;
import java.nio.file.*;
import java.util.*;
public class Parts {
    @Intercept("net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry")
    public static class Fab { public static void register(Value r, Value t, Value p) { System.out.println("FAB " + t + "   <=   " + p + "  " + p.getClass().getSimpleName()); } }
    @Intercept("net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent")
    public static class Neo { public static void registerSpriteSet(Value r, Value t, Value p) { System.out.println("NEO " + t + "   <=   " + p); }
        public static void registerSpecial(Value r, Value t, Value p) { System.out.println("SPE " + t + "   <=   " + p); } }
    public static void main(String[] a) throws Exception {
        ConduitContext c = ConduitContext.load(Path.of(a[0])); c.addNestedJars(Path.of(a[0]), "META-INF/jars"); c.addNestedJars(Path.of(a[0]), "META-INF/jarjar");
        for (int i = 1; i < a.length; i++) c.addContextJar(Path.of(a[i]));
        VirtualMachine vm = VirtualMachineFactory.create(c).await(); vm.intercept(Fab.class, Neo.class); vm.execute();
    }
}
