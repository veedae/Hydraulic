import net.minecraft.client.model.geom.*;
import java.util.*;
public class RunLayers {
    public static void main(String[] a) throws Exception {
        long t = System.nanoTime();
        try { var roots = net.minecraft.client.model.geom.LayerDefinitions.createRoots(); System.out.println("roots without bootstrap " + roots.size()); }
        catch (Throwable e) { System.out.println("needs bootstrap: " + e + " " + e.getCause());
            net.minecraft.SharedConstants.tryDetectVersion(); net.minecraft.server.Bootstrap.bootStrap();
        }
        System.out.println((System.nanoTime() - t) / 1000000 + " ms");
        var m = net.minecraft.client.model.player.PlayerModel.createMesh(net.minecraft.client.model.geom.builders.CubeDeformation.NONE, true);
        System.out.println(m.getRoot().getChildren());
        System.exit(0);
    }
}
