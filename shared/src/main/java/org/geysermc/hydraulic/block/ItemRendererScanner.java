package org.geysermc.hydraulic.block;

import org.geysermc.conduit.ConduitContext;
import org.geysermc.conduit.asm.ClassInfo;
import org.geysermc.conduit.asm.ClassScanner;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.constant.ClassDesc;
import java.lang.reflect.AccessFlag;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.StreamSupport;

/**
 * Finds the block entities of a mod whose renderers draw items, by reading the mod's client code.
 */
final class ItemRendererScanner {
    private static final String ITEM_DRAWER = "net/minecraft/client/renderer/item/ItemModelResolver";
    private static final String EXTRACT_METHOD = "extractRenderState";
    /** The arguments of the method that reads what to draw from a block entity, after the block entity and the state. */
    private static final List<ClassDesc> EXTRACT_ARGUMENTS = List.of(
            ClassDesc.ofDescriptor("F"), ClassDesc.of("net.minecraft.world.phys.Vec3"),
            ClassDesc.of("net.minecraft.client.renderer.feature.ModelFeatureRenderer$CrumblingOverlay")
    );

    private ItemRendererScanner() {
    }

    /**
     * Runs the scan.
     *
     * @param code the code of the mod
     * @return the names of the block entities' classes
     */
    @NotNull
    static Set<String> scan(@NotNull ConduitContext code) {
        Set<String> blockEntities = new HashSet<>();
        for (ClassInfo type : ClassScanner.scanAll(code.classLoader())) {
            ClassModel renderer = read(code, type.name());
            if (!drawsItems(renderer)) {
                continue;
            }
            renderer.methods().stream()
                    .filter(method -> method.methodName().equalsString(EXTRACT_METHOD) && !method.flags().has(AccessFlag.SYNTHETIC))
                    .map(method -> method.methodTypeSymbol().parameterList())
                    .filter(arguments -> arguments.size() == 5 && arguments.subList(2, 5).equals(EXTRACT_ARGUMENTS))
                    .forEach(arguments -> blockEntities.add(name(arguments.getFirst())));
        }
        return blockEntities;
    }

    private static boolean drawsItems(ClassModel type) {
        return StreamSupport.stream(type.constantPool().spliterator(), false)
                .anyMatch(entry -> entry instanceof ClassEntry used && used.asInternalName().equals(ITEM_DRAWER));
    }

    private static String name(ClassDesc type) {
        return type.packageName() + "." + type.displayName();
    }

    private static ClassModel read(ConduitContext code, String className) {
        try (InputStream type = code.classLoader().getResourceAsStream(className + ".class")) {
            return ClassFile.of().parse(type.readAllBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
