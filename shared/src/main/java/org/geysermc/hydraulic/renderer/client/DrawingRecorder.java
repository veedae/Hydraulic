package org.geysermc.hydraulic.renderer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector.CustomGeometryRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;
import org.geysermc.hydraulic.renderer.DrawnCube;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Keeps the cubes of everything that is drawn. Text, items and the like aren't, as those depend on what is in a block.
 */
final class DrawingRecorder implements InvocationHandler {
    private static final int RGB = 0xFFFFFF;

    private final SubmitNodeCollector collector = (SubmitNodeCollector) Proxy.newProxyInstance(
            DrawingRecorder.class.getClassLoader(), new Class<?>[] {SubmitNodeCollector.class}, this);
    private final List<DrawnSprite> sprites = new ArrayList<>();
    private List<DrawnCube> cubes = new ArrayList<>();

    /**
     * Gets what renderers can draw to.
     *
     * @return the collector
     */
    @NotNull
    SubmitNodeCollector collector() {
        return this.collector;
    }

    /**
     * Gets the sprite of a texture.
     *
     * @param id the texture
     * @return the sprite
     */
    @NotNull
    TextureAtlasSprite sprite(@NotNull SpriteId id) {
        DrawnSprite sprite = this.sprites.stream()
                .filter(known -> known.texture().equals(id.texture()))
                .findFirst()
                .orElseGet(() -> {
                    DrawnSprite added = new DrawnSprite(id.texture(), this.sprites.size() + 1);
                    this.sprites.add(added);
                    return added;
                });
        // The loader of this class replaces the client's sprites with Hydraulic's
        return (TextureAtlasSprite) (Object) sprite;
    }

    /**
     * Gets everything that was drawn since the last time.
     *
     * @return the cubes
     */
    @NotNull
    List<DrawnCube> takeCubes() {
        List<DrawnCube> drawn = this.cubes;
        this.cubes = new ArrayList<>();
        return drawn;
    }

    // Most of the collector's methods aren't needed, and platforms add some more
    @Override
    @Nullable
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        if (method.isDefault()) {
            return InvocationHandler.invokeDefault(proxy, method, args);
        }

        switch (method.getName()) {
            case "order" -> {
                return proxy;
            }
            case "submitModel" -> this.drawModel(args);
            case "submitCustomGeometry" -> {
                QuadRecorder quads = new QuadRecorder(this, texture(args[1]));
                ((CustomGeometryRenderer) args[2]).render(((PoseStack) args[0]).last(), quads);
            }
            default -> {
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private void drawModel(Object[] args) {
        Model<Object> model = (Model<Object>) args[0];
        model.setupAnim(args[1]);

        PoseStack poseStack = (PoseStack) args[2];
        int color = (int) args[6];
        Identifier texture = args[7] instanceof DrawnSprite sprite ? sprite.texture() : texture(args[3]);
        if (texture == null) {
            return;
        }

        ModelPart root = model.root();
        root.visit(poseStack, (pose, path, _, cube) -> {
            if (!isVisible(root, path)) {
                return;
            }

            List<DrawnCube.Face> faces = Arrays.stream(cube.polygons).map(DrawingRecorder::face).toList();
            this.cubes.add(new DrawnCube(texture, color & RGB, new Matrix4f(pose.pose()), faces));
        });
    }

    /**
     * Adds a face that isn't part of a model.
     *
     * @param texture the texture, or null if the positions on it are of a sprite
     * @param color the color of the face
     * @param corners the corners of the face
     */
    void drawFace(@Nullable Identifier texture, int color, @NotNull List<DrawnCube.Corner> corners) {
        int index = Math.round((corners.getFirst().u() - 0.5f) / DrawnSprite.SPACING);
        Identifier drawn = texture;
        List<DrawnCube.Corner> moved = corners;
        if (index > 0 && index <= this.sprites.size()) {
            drawn = this.sprites.get(index - 1).texture();
            moved = corners.stream()
                    .map(corner -> new DrawnCube.Corner(corner.position(), corner.u() - index * DrawnSprite.SPACING, corner.v()))
                    .toList();
        }

        DrawnCube cube = drawn == null ? null : DrawnCube.ofFace(drawn, color & RGB, moved);
        if (cube != null) {
            this.cubes.add(cube);
        }
    }

    private static DrawnCube.Face face(ModelPart.Polygon polygon) {
        return new DrawnCube.Face(Arrays.stream(polygon.vertices())
                .map(vertex -> new DrawnCube.Corner(new Vector3f(vertex.worldX(), vertex.worldY(), vertex.worldZ()), vertex.u(), vertex.v()))
                .toList());
    }

    private static boolean isVisible(ModelPart root, String path) {
        ModelPart part = root;
        for (String child : path.split("/")) {
            part = child.isEmpty() ? part : part.getChild(child);
            if (!part.visible) {
                return false;
            }
        }
        return !part.skipDraw;
    }

    @Nullable
    private static Identifier texture(@Nullable Object renderType) {
        Identifier file = renderType instanceof DrawnTexture drawn ? drawn.file() : null;
        if (file == null || file.getPath().startsWith("textures/atlas/")) {
            return null;
        }

        String path = file.getPath();
        return file.withPath(path.substring(path.startsWith("textures/") ? "textures/".length() : 0, path.endsWith(".png") ? path.length() - ".png".length() : path.length()));
    }
}
