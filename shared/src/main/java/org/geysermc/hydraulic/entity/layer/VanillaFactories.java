package org.geysermc.hydraulic.entity.layer;

import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.entity.JavaEntityModel;
import org.geysermc.hydraulic.entity.layer.geom.CubeDeformation;
import org.geysermc.hydraulic.entity.layer.geom.LayerDefinition;
import org.geysermc.hydraulic.entity.layer.geom.MeshDefinition;
import org.geysermc.hydraulic.entity.vanilla.VanillaModels;
import org.jetbrains.annotations.NotNull;

import java.lang.invoke.CallSite;
import java.lang.invoke.ConstantCallSite;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Arrays;
import java.util.List;

/**
 * Answers the calls mods make to vanilla's own model factories, such as {@code PlayerModel.createMesh}, from the
 * bundle Hydraulic ships.
 */
public final class VanillaFactories {
    private VanillaFactories() {
    }

    /**
     * Links a call to a vanilla factory.
     *
     * @param lookup the lookup of the class making the call
     * @param method the factory method
     * @param type the type of the call
     * @param owner the internal name of the vanilla class declaring the factory
     * @return the call site
     */
    @NotNull
    public static CallSite bootstrap(@NotNull MethodHandles.Lookup lookup, @NotNull String method, @NotNull MethodType type,
                                     @NotNull String owner) throws ReflectiveOperationException {
        MethodHandle create = MethodHandles.lookup().findStatic(VanillaFactories.class, "create",
                MethodType.methodType(Object.class, String.class, String.class, Class.class, Object[].class));
        return new ConstantCallSite(MethodHandles.insertArguments(create, 0, owner, method, type.returnType())
                .asCollector(Object[].class, type.parameterCount()).asType(type));
    }

    /**
     * Calls a vanilla factory.
     *
     * @param owner the internal name of the class declaring it
     * @param method the factory method
     * @param returned whether it returns a {@link LayerDefinition} or a {@link MeshDefinition}
     * @param args the arguments it is called with
     * @return the definition
     */
    @NotNull
    static Object create(@NotNull String owner, @NotNull String method, @NotNull Class<?> returned, @NotNull Object... args) {
        List<Value> values = Arrays.stream(args)
                .map(arg -> Value.literal(arg instanceof Boolean flag ? Integer.valueOf(flag ? 1 : 0) : arg))
                .toList();
        JavaEntityModel model = VanillaModels.get().layer(owner, method, values);
        if (model == null) {
            throw new UnsupportedOperationException(owner + "." + method + " is not a factory Hydraulic knows");
        }

        CubeDeformation deformation = CubeDeformation.NONE;
        for (Object arg : args) {
            if (arg instanceof CubeDeformation given) {
                deformation = given;
            }
        }

        MeshDefinition mesh = MeshDefinition.of(model, deformation);
        return returned == MeshDefinition.class ? mesh : LayerDefinition.create(mesh, model.textureWidth(), model.textureHeight());
    }
}
