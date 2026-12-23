package org.geysermc.hydraulic.util;

import net.kyori.adventure.key.Key;
import org.geysermc.hydraulic.Constants;
import org.geysermc.pack.bedrock.resource.BedrockResourcePack;
import org.geysermc.pack.bedrock.resource.models.entity.ModelEntity;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.Geometry;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.geometry.Bones;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.geometry.Description;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.geometry.bones.Cubes;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.geometry.bones.cubes.Uv;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.geometry.bones.cubes.uv.Down;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.geometry.bones.cubes.uv.East;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.geometry.bones.cubes.uv.North;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.geometry.bones.cubes.uv.South;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.geometry.bones.cubes.uv.Up;
import org.geysermc.pack.bedrock.resource.models.entity.modelentity.geometry.bones.cubes.uv.West;
import org.geysermc.pack.converter.type.model.ModelStitcher;
import org.jetbrains.annotations.NotNull;
import team.unnamed.creative.model.Model;

import java.util.List;
import java.util.function.Function;

public class GeoUtil {
    private static final String FORMAT_VERSION = "1.16.0";
    private static final int SCALE = 16;

    // Keeps the names of vanilla's models apart from Bedrock's own geometry
    private static final String VANILLA_NAMESPACE = "java";

    private static final String EMPTY_KEY = "empty";

    public static final String EMPTY_GEOMETRY = sharedName(EMPTY_KEY);

    // Referenced by the fluid culling rules
    public static final String FLUID_BONE = "fluid";

    private static final String CUBE_KEY = "cube";

    public static final String CUBE_GEOMETRY = sharedName(CUBE_KEY);
    public static final String CUBE_BONE = "cube";

    /**
     * Get the closest model in the parent chain that defines elements
     * Models with the same elements only differ in textures, so they share their geometry
     *
     * @param model the model
     * @param provider the model provider
     * @return the model with the elements
     */
    @NotNull
    public static Model elementsSource(@NotNull Model model, @NotNull ModelStitcher.Provider provider) {
        Model current = model;
        while (current.elements().isEmpty() && current.parent() != null) {
            Model parent = provider.model(current.parent());
            if (parent == null) {
                break;
            }

            current = parent;
        }

        return current;
    }

    /**
     * Get the key to convert a block model with, which has the folders in its name
     * Bedrock geometries aren't in folders, so models with the same name would replace each other
     *
     * @param model the key of the Java model, e.g. {@code block/window/parent/base}
     * @return the key with a unique name, e.g. {@code block/window_parent_base}
     */
    @NotNull
    public static Key flatKey(@NotNull Key model) {
        String value = model.value();
        int name = value.indexOf('/') + 1;
        String namespace = model.namespace().equals(Key.MINECRAFT_NAMESPACE) ? VANILLA_NAMESPACE : model.namespace();
        return Key.key(namespace, value.substring(0, name) + value.substring(name).replace('/', '_'));
    }

    /**
     * Get the geometry name for a block model
     *
     * @param model the key of the Java model
     * @return the geometry name
     */
    @NotNull
    public static String blockGeometry(@NotNull Key model) {
        Key key = flatKey(model);
        return "geometry." + key.namespace() + "." + key.value().substring(key.value().indexOf('/') + 1);
    }

    /**
     * Get the geometry name for a fluid level
     *
     * @param level the Java {@code LiquidBlock} level (0-15)
     * @return the geometry name
     */
    @NotNull
    public static String fluidGeometry(int level) {
        return sharedName(fluidKey(level));
    }

    public static void addSharedGeometries(@NotNull BedrockResourcePack pack) {
        addShared(pack, EMPTY_KEY, GeoUtil::empty);
        addShared(pack, CUBE_KEY, name -> cube(name, CUBE_BONE, SCALE, 1));

        for (int level = 0; level <= 8; level++) {
            float height = fluidHeight(level);
            // Fluid textures are twice the size, so the sides only use half of them
            addShared(pack, fluidKey(level), name -> cube(name, FLUID_BONE, height, 0.5f));
        }
    }

    private static void addShared(@NotNull BedrockResourcePack pack, @NotNull String key, @NotNull Function<String, ModelEntity> factory) {
        pack.addBlockModel(factory.apply(sharedName(key)), key + ".json");
    }

    private static String sharedName(String key) {
        return "geometry." + Constants.MOD_ID + "." + key;
    }

    private static String fluidKey(int level) {
        return "fluid_" + Math.min(level, 8);
    }

    private static float fluidHeight(int level) {
        if (level >= 8) {
            return SCALE;
        }

        return (8 - level) / 9f * SCALE;
    }

    /**
     * Create a model entity with a single cube
     *
     * @param geoName the name of the geometry
     * @param boneName the name of the bone holding the cube
     * @param height the height of the cube in pixels
     * @param sideUvScale the scale of the side UVs
     * @return the created model entity
     */
    private static ModelEntity cube(String geoName, String boneName, float height, float sideUvScale) {
        ModelEntity modelEntity = empty(geoName);

        Cubes cube = new Cubes();
        cube.origin(new float[] { -SCALE / 2f, 0, -SCALE / 2f });
        cube.size(new float[] { SCALE, height, SCALE });

        Uv uv = new Uv();
        float[] sideUv = new float[] { 0, (SCALE - height) * sideUvScale };
        float[] sideSize = new float[] { SCALE * sideUvScale, height * sideUvScale };

        North north = new North();
        north.uv(sideUv);
        north.uvSize(sideSize);
        uv.north(north);

        South south = new South();
        south.uv(sideUv);
        south.uvSize(sideSize);
        uv.south(south);

        East east = new East();
        east.uv(sideUv);
        east.uvSize(sideSize);
        uv.east(east);

        West west = new West();
        west.uv(sideUv);
        west.uvSize(sideSize);
        uv.west(west);

        Up up = new Up();
        up.uv(new float[] { 0, 0 });
        up.uvSize(new float[] { SCALE, SCALE });
        uv.up(up);

        Down down = new Down();
        down.uv(new float[] { 0, 0 });
        down.uvSize(new float[] { SCALE, SCALE });
        uv.down(down);

        cube.uv(uv);

        Bones bone = new Bones();
        bone.name(boneName);
        bone.pivot(new float[] { 0, 0, 0 });
        bone.cubes(List.of(cube));

        modelEntity.geometry().getFirst().bones(List.of(bone));

        return modelEntity;
    }

    /**
     * Create an empty model entity
     *
     * @param geoName the name of the geometry
     * @return the created model entity
     */
    private static ModelEntity empty(String geoName) {
        ModelEntity modelEntity = new ModelEntity();
        modelEntity.formatVersion(FORMAT_VERSION);

        Geometry geometry = new Geometry();

        Description description = new Description();
        description.identifier(geoName);
        description.textureWidth(SCALE);
        description.textureHeight(SCALE);
        description.visibleBoundsWidth(2);
        description.visibleBoundsHeight(2);
        description.visibleBoundsOffset(new float[] { 0.0f, 0.25f, 0.0f });
        geometry.description(description);

        modelEntity.geometry(List.of(geometry));

        return modelEntity;
    }
}
