package org.geysermc.hydraulic.block.obj;

import com.google.auto.service.AutoService;
import net.kyori.adventure.key.Key;
import net.minecraft.resources.Identifier;
import org.geysermc.hydraulic.block.CubeBaker;
import org.geysermc.hydraulic.pack.AssetGenerator;
import org.geysermc.hydraulic.pack.ModAssets;
import org.geysermc.hydraulic.platform.mod.ModInfo;
import org.geysermc.hydraulic.renderer.DrawnCube;
import org.geysermc.hydraulic.util.IOUtil;
import org.geysermc.hydraulic.util.ImageUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import team.unnamed.creative.ResourcePack;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.model.ModelTexture;
import team.unnamed.creative.model.ModelTextures;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Turns models that NeoForge loads from OBJ files into normal ones.
 */
@AutoService(AssetGenerator.class)
public final class ObjModels implements AssetGenerator {
    private static final Logger LOGGER = LoggerFactory.getLogger("ObjModels");
    private static final Identifier NO_TEXTURE = Identifier.fromNamespaceAndPath("hydraulic", "obj");
    private static final String EXTENSION = ".obj";

    @Override
    public void generate(@NotNull ModInfo mod, @NotNull ModAssets assets, @NotNull ResourcePack pack) {
        // Many models only change the textures of the same file, so the shape is in a parent that they share
        Map<Key, Boolean> shapes = new HashMap<>();
        for (Model model : assets.models()) {
            ObjReference obj = ((ExtendedModel) model).hydraulic$obj();
            Path file = obj == null ? null : file(mod, obj.file());
            if (file == null) {
                continue;
            }

            Key shape = shapeKey(obj, model.parent());
            if (shapes.computeIfAbsent(shape, key -> addShape(mod, pack, file, obj, key, model.parent()))) {
                pack.model(Model.model()
                        .key(model.key())
                        .parent(shape)
                        .textures(model.textures())
                        .display(model.display())
                        .ambientOcclusion(model.ambientOcclusion())
                        .build());
            }
        }
    }

    private static boolean addShape(ModInfo mod, ResourcePack pack, Path file, ObjReference obj, Key key, @Nullable Key parent) {
        try {
            List<ObjFile.Face> faces = ObjFile.read(readLines(file), obj.flipped(), name ->
                    readMaterials(mod, Objects.requireNonNullElseGet(obj.materials(), () -> ObjReference.relative(obj.file(), name))));
            pack.model(shape(faces).key(key).parent(parent).build());
            return true;
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Failed to read {}", obj.file(), e);
            return false;
        }
    }

    /**
     * Makes a model with the shape of an OBJ file.
     *
     * @param faces the faces in the file
     * @return the model, which has no key yet
     */
    @NotNull
    static Model.Builder shape(@NotNull List<ObjFile.Face> faces) {
        Map<String, ModelTexture> textures = new HashMap<>();
        List<Element> elements = new ArrayList<>();
        for (ObjFile.Face face : FaceMerger.merge(faces)) {
            ObjFile.Material material = face.material();
            String slot = material.texture().substring(material.texture().lastIndexOf('#') + 1);
            if (!material.texture().startsWith("#")) {
                slot = slot.replaceAll("[^a-z0-9_]", "_");
                textures.put(slot, ModelTexture.ofKey(Key.key(material.texture())));
            }

            for (List<DrawnCube.Corner> corners : FaceSlicer.slice(face.corners())) {
                DrawnCube cube = DrawnCube.ofFace(NO_TEXTURE, ImageUtil.UNTINTED, corners);
                Element element = cube == null ? null : CubeBaker.bake(cube, slot, material.tintIndex());
                if (element != null) {
                    elements.add(element);
                }
            }
        }
        return Model.model().elements(elements).textures(ModelTextures.builder().variables(textures).build());
    }

    private static Map<String, ObjFile.Material> readMaterials(ModInfo mod, @Nullable Identifier location) {
        Path file = location == null ? null : file(mod, location);
        try {
            return file == null ? Map.of() : ObjFile.readMaterials(readLines(file));
        } catch (IOException e) {
            LOGGER.error("Failed to read {}", location, e);
            return Map.of();
        }
    }

    private static List<String> readLines(Path file) throws IOException {
        try (BufferedReader reader = IOUtil.reader(file)) {
            return reader.lines().toList();
        }
    }

    @Nullable
    private static Path file(ModInfo mod, Identifier location) {
        return mod.resolveFile("assets/" + location.getNamespace() + "/" + location.getPath());
    }

    private static Key shapeKey(ObjReference obj, @Nullable Key parent) {
        String path = obj.file().getPath();
        List<String> parts = new ArrayList<>();
        parts.add(path.endsWith(EXTENSION) ? path.substring(0, path.length() - EXTENSION.length()) : path);
        if (obj.flipped()) {
            parts.add("flipped");
        }
        if (obj.materials() != null) {
            parts.add(obj.materials().getPath());
        }
        if (parent != null) {
            parts.add(parent.value());
        }
        return Key.key(obj.file().getNamespace(), String.join("/", parts));
    }
}
