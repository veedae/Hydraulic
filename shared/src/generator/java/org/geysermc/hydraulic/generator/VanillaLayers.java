package org.geysermc.hydraulic.generator;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.client.model.geom.LayerDefinitions;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDefinition;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MaterialDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.builders.UVPair;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.entity.JavaEntityModel;
import org.geysermc.hydraulic.entity.vanilla.VanillaModels;
import org.joml.Vector3fc;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Builds vanilla's entity model layers by running its own code, which doesn't need a game to be running.
 */
final class VanillaLayers {
    private static final Gson GSON = new Gson();

    private VanillaLayers() {
    }

    /**
     * Builds the geometry of every layer location of vanilla's.
     *
     * @param modelLayers the class declaring vanilla's layer locations
     * @return the geometry of each location, by the name of the field holding the location
     */
    static JsonObject locations(Class<?> modelLayers) throws ReflectiveOperationException {
        Map<ModelLayerLocation, LayerDefinition> roots = LayerDefinitions.createRoots();
        JsonObject locations = new JsonObject();
        for (Field field : modelLayers.getDeclaredFields()) {
            if (field.getType() != ModelLayerLocation.class) {
                continue;
            }

            field.setAccessible(true);
            ModelLayerLocation location = (ModelLayerLocation) field.get(null);
            LayerDefinition definition = roots.get(location);
            if (definition != null) {
                add(locations, field.getName(), model(location.model().getNamespace(), location.model().getPath(), location.layer(), definition));
            }
        }
        return locations;
    }

    /**
     * Builds the geometry of the factories a vanilla model class has, which mods start their own models from. What
     * they are given is left at its default, apart from switches, such as whether a player's arms are slim.
     *
     * @param modelClass the model class
     * @param layers the geometry of each factory, by the key of the call to it
     */
    static void factories(Class<?> modelClass, JsonObject layers) throws ReflectiveOperationException {
        for (Method method : modelClass.getDeclaredMethods()) {
            Class<?> returned = method.getReturnType();
            if (!Modifier.isStatic(method.getModifiers()) || returned != LayerDefinition.class && returned != MeshDefinition.class) {
                continue;
            }

            method.setAccessible(true);
            for (List<Object> args : arguments(method.getParameterTypes())) {
                Object built = method.invoke(null, args.toArray());
                LayerDefinition definition = built instanceof MeshDefinition mesh ? LayerDefinition.create(mesh, 0, 0) : (LayerDefinition) built;
                String key = VanillaModels.layerKey(modelClass.getName().replace('.', '/'), method.getName(), args.stream()
                        .map(arg -> Value.literal(arg instanceof Boolean flag ? flag ? 1 : 0 : arg)).toList());
                add(layers, key, model("minecraft", key, null, definition));
            }
        }
    }

    private static void add(JsonObject models, String key, JavaEntityModel model) {
        if (!model.parts().isEmpty()) {
            models.add(key, GSON.toJsonTree(model));
        }
    }

    // Every combination of arguments worth calling a factory with, none if it takes something else
    private static List<List<Object>> arguments(Class<?>[] parameters) {
        List<List<Object>> combinations = List.of(List.of());
        for (Class<?> parameter : parameters) {
            List<Object> options = parameter == CubeDeformation.class ? List.of(CubeDeformation.NONE)
                    : parameter == float.class ? List.of(0f)
                    : parameter == boolean.class ? List.of(false, true)
                    : List.of();
            List<List<Object>> next = new ArrayList<>();
            for (List<Object> combination : combinations) {
                for (Object option : options) {
                    List<Object> extended = new ArrayList<>(combination);
                    extended.add(option);
                    next.add(extended);
                }
            }
            combinations = next;
        }
        return combinations;
    }

    private static JavaEntityModel model(String namespace, String path, String layer, LayerDefinition definition) throws ReflectiveOperationException {
        MeshDefinition mesh = read(definition, "mesh");
        MaterialDefinition material = read(definition, "material");
        // Scaling a mesh scales its root, about the point the model stands on
        PartPose root = read(mesh.getRoot(), "partPose");
        return new JavaEntityModel(namespace, path, layer, read(material, "xTexSize"), read(material, "yTexSize"), parts(mesh.getRoot()), root.xScale());
    }

    private static List<JavaEntityModel.Part> parts(PartDefinition parent) throws ReflectiveOperationException {
        List<JavaEntityModel.Part> parts = new ArrayList<>();
        for (Map.Entry<String, PartDefinition> child : parent.getChildren()) {
            PartPose pose = read(child.getValue(), "partPose");
            List<CubeDefinition> cubes = read(child.getValue(), "cubes");
            List<JavaEntityModel.Cube> converted = new ArrayList<>(cubes.size());
            for (CubeDefinition cube : cubes) {
                converted.add(cube(cube));
            }

            parts.add(new JavaEntityModel.Part(
                    child.getKey(),
                    new JavaEntityModel.Pose(pose.x(), pose.y(), pose.z(), pose.xRot(), pose.yRot(), pose.zRot(), pose.xScale()),
                    converted,
                    parts(child.getValue())
            ));
        }
        return parts;
    }

    private static JavaEntityModel.Cube cube(CubeDefinition cube) throws ReflectiveOperationException {
        UVPair texCoord = read(cube, "texCoord");
        Vector3fc origin = read(cube, "origin");
        Vector3fc dimensions = read(cube, "dimensions");
        return new JavaEntityModel.Cube(
                (int) texCoord.u(), (int) texCoord.v(),
                origin.x(), origin.y(), origin.z(),
                dimensions.x(), dimensions.y(), dimensions.z(),
                read(read(cube, "grow"), "growX"),
                read(cube, "mirror")
        );
    }

    @SuppressWarnings("unchecked")
    private static <T> T read(Object owner, String name) throws ReflectiveOperationException {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return (T) field.get(owner);
    }
}
