package org.geysermc.hydraulic.generator;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.client.model.geom.ModelLayers;
import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.Summary;
import org.geysermc.conduit.VirtualMachine;
import org.geysermc.conduit.VirtualMachineFactory;
import org.geysermc.hydraulic.entity.RendererReader;
import org.geysermc.hydraulic.entity.animation.RenderStateDefaults;
import org.geysermc.hydraulic.entity.animation.Values;
import org.geysermc.hydraulic.entity.vanilla.SummaryCodec;
import org.geysermc.hydraulic.entity.vanilla.VanillaModels;

import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.MethodModel;
import java.lang.reflect.AccessFlag;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Reads vanilla's entity model layers and model code from the client jar into the bundle Hydraulic
 * ships, for mods that reuse them on a server where the client jar isn't present.
 */
public final class VanillaModelsGenerator {
    private static final String MODELS = "net/minecraft/client/model/";
    private static final String RENDERERS = "net/minecraft/client/renderer/entity/";
    private static final String RENDER_STATES = RENDERERS + "state/";
    private static final String GEOMETRY = "net/minecraft/client/model/geom/";
    private static final String FROM_ROOT = "(Lnet/minecraft/client/model/geom/ModelPart;)V";

    // Kept as calls, as they are what the converter reads, or what Molang replaces.
    private static final String[] OPAQUE = {
        "net.minecraft.util.Mth",
        "net.minecraft.client.model.geom.",
        "net.minecraft.client.animation.",
        "net.minecraft.client.model.Model",
        "net.minecraft.client.model.EntityModel"
    };

    // Kept as calls when reading renderers, as the server has these itself.
    private static final String[] SERVER_SIDE = {
        "net.minecraft.core.",
        "net.minecraft.resources.",
        "net.minecraft.util.",
        "net.minecraft.world.",
        "net.minecraft.client.model.",
        "com."
    };

    public static void main(String[] args) throws IOException, ReflectiveOperationException {
        Path output = Path.of(args[0]);
        List<Path> jars = Arrays.stream(args).skip(1).map(Path::of).toList();
        ConduitContext context = ConduitContext.load(jars.toArray(Path[]::new));
        VirtualMachine vm = VirtualMachineFactory.create(context).await().opaque(OPAQUE);
        VirtualMachine rendererVm = VirtualMachineFactory.create(context).await().opaque(SERVER_SIDE);

        JsonObject layers = new JsonObject();
        JsonObject models = new JsonObject();
        JsonObject states = new JsonObject();
        JsonObject renderers = new JsonObject();
        for (Path jar : jars) {
            try (JarFile file = new JarFile(jar.toFile())) {
                Enumeration<JarEntry> entries = file.entries();
                while (entries.hasMoreElements()) {
                    String name = entries.nextElement().getName();
                    if (name.startsWith(RENDER_STATES) && name.endsWith(".class")) {
                        String owner = name.substring(0, name.length() - ".class".length());
                        try (InputStream in = file.getInputStream(file.getEntry(name))) {
                            ClassModel model = ClassFile.of().parse(in.readAllBytes());
                            states.add(owner, RenderStateDefaults.StateClass.of(model, RenderStateDefaults.summarize(vm, owner)).write());
                        } catch (RuntimeException e) {
                            System.err.println("Skipping render state " + owner + ": " + e);
                        }
                        continue;
                    }

                    if (name.startsWith(RENDERERS) && name.indexOf('/', RENDERERS.length()) < 0 && name.endsWith("Renderer.class")) {
                        try (InputStream in = file.getInputStream(file.getEntry(name))) {
                            renderer(context, rendererVm, ClassFile.of().parse(in.readAllBytes()), renderers);
                        }
                        continue;
                    }

                    if (!name.startsWith(MODELS) || name.startsWith(GEOMETRY) || !name.endsWith(".class") || name.contains("$")) {
                        continue;
                    }

                    String owner = name.substring(0, name.length() - ".class".length());
                    VanillaLayers.factories(Class.forName(owner.replace('/', '.')), layers);
                    model(vm, owner, models);
                }
            }
        }

        JsonObject locations = VanillaLayers.locations(ModelLayers.class);

        JsonObject bundle = new JsonObject();
        bundle.add("layers", layers);
        bundle.add("locations", locations);
        bundle.add("models", models);
        bundle.add("states", states);
        bundle.add("renderers", renderers);
        Files.createDirectories(output.getParent());
        Files.writeString(output, new Gson().toJson(bundle));
        System.out.println("Wrote " + layers.size() + " vanilla layers, " + locations.size() + " vanilla layer locations, " + models.size()
            + " vanilla models, " + states.size() + " vanilla render states and " + renderers.size() + " vanilla renderers to " + output.getParent());
    }

    private static void renderer(ConduitContext context, VirtualMachine vm, ClassModel renderer, JsonObject renderers) {
        String owner = renderer.thisClass().asInternalName();
        String superclass = renderer.superclass().orElseThrow().asInternalName();
        JsonObject json = new JsonObject();
        json.addProperty(VanillaModels.SUPERCLASS, superclass);
        for (MethodModel method : renderer.methods()) {
            String name = method.methodName().stringValue();
            String descriptor = method.methodTypeSymbol().descriptorString();
            if (name.equals("<init>")) {
                summary(vm, owner, name, descriptor, VanillaModels.constructorKey(method.methodTypeSymbol().parameterCount()), json);
            } else if (name.equals(VanillaModels.EXTRACT_RENDER_STATE) && !method.flags().has(AccessFlag.SYNTHETIC)) {
                // Most of this is inherited, which would repeat it for every renderer
                VirtualMachine own = VirtualMachineFactory.create(context).await().opaque(SERVER_SIDE).opaque(superclass.replace('/', '.'));
                summary(own, owner, name, descriptor, name, json);
            }
        }

        summary(vm, owner, VanillaModels.GET_TEXTURE_LOCATION, null, VanillaModels.GET_TEXTURE_LOCATION, json);
        // Living entities are all drawn the same way
        if (!json.has(VanillaModels.GET_TEXTURE_LOCATION)) {
            summary(vm, owner, VanillaModels.SUBMIT, null, VanillaModels.SUBMIT, json);
        }

        renderers.add(owner, json);
    }

    private static void summary(VirtualMachine vm, String owner, String method, String descriptor, String key, JsonObject out) {
        try {
            Summary summary = vm.summarize(owner, method, descriptor);
            if (summary != null) {
                out.add(key, SummaryCodec.write(Values.map(summary, value -> RendererReader.applyPathFunction(vm, value))));
            }
        } catch (RuntimeException e) {
            System.err.println("Skipping " + owner + "." + method + ": " + e);
        }
    }

    private static void model(VirtualMachine vm, String owner, JsonObject models) {
        try {
            Summary setupAnim = vm.summarize(owner, "setupAnim", null);
            if (setupAnim == null) {
                return;
            }

            Summary constructor = vm.summarize(owner, "<init>", FROM_ROOT);
            if (constructor == null) {
                constructor = vm.summarize(owner, "<init>", null);
            }
            if (constructor == null) {
                return;
            }

            JsonObject model = new JsonObject();
            model.add("constructor", SummaryCodec.write(constructor));
            model.add("setupAnim", SummaryCodec.write(setupAnim));
            models.add(owner, model);
        } catch (RuntimeException e) {
            System.err.println("Skipping model " + owner + ": " + e);
        }
    }
}
