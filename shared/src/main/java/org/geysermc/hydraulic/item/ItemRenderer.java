package org.geysermc.hydraulic.item;

import org.geysermc.hydraulic.block.DefaultUvs;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import team.unnamed.creative.base.CubeFace;
import team.unnamed.creative.base.Vector3Float;
import team.unnamed.creative.model.Element;
import team.unnamed.creative.model.ElementFace;
import team.unnamed.creative.model.ElementRotation;
import team.unnamed.creative.model.ItemTransform;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.model.ModelTexture;
import team.unnamed.creative.texture.TextureUV;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.function.Function;

/**
 * Draws the icon of an item with a 3D model the way Java shows it in an inventory, as Bedrock only shows images there.
 */
final class ItemRenderer {
    private static final int SIZE = 64;
    private static final int MIN_ALPHA = 26;
    private static final float PIXELS_PER_BLOCK = 16;

    private final Model model;
    private final Function<ModelTexture, BufferedImage> textures;
    private final BufferedImage icon = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
    private final float[] depths = new float[SIZE * SIZE];

    private ItemRenderer(Model model, Function<ModelTexture, BufferedImage> textures) {
        this.model = model;
        this.textures = textures;
        Arrays.fill(this.depths, Float.NEGATIVE_INFINITY);
    }

    /**
     * Draws an icon.
     *
     * @param model the stitched model of the item
     * @param textures gets the image of a texture, or null if there is none
     * @return the icon
     */
    @NotNull
    static BufferedImage render(@NotNull Model model, @NotNull Function<ModelTexture, @Nullable BufferedImage> textures) {
        ItemRenderer renderer = new ItemRenderer(DefaultUvs.fill(model), textures);
        Matrix4f view = view(model.display().get(ItemTransform.Type.GUI));
        for (Element element : renderer.model.elements()) {
            renderer.draw(element, new Matrix4f(view).mul(rotation(element.rotation())));
        }
        return renderer.icon;
    }

    // From the pixels of the model to those of the icon. A block fills the icon if it isn't transformed
    private static Matrix4f view(@Nullable ItemTransform transform) {
        Matrix4f view = new Matrix4f().translation(SIZE / 2f, SIZE / 2f, 0).scale(SIZE, -SIZE, SIZE);
        if (transform != null) {
            Vector3Float move = transform.translation().divide(PIXELS_PER_BLOCK);
            Vector3Float turn = transform.rotation();
            Vector3Float scale = transform.scale();
            view.translate(move.x(), move.y(), move.z())
                    .rotateXYZ(radians(turn.x()), radians(turn.y()), radians(turn.z()))
                    .scale(scale.x(), scale.y(), scale.z());
        }
        return view.translate(-0.5f, -0.5f, -0.5f).scale(1 / PIXELS_PER_BLOCK);
    }

    private static Matrix4f rotation(@Nullable ElementRotation rotation) {
        if (rotation == null) {
            return new Matrix4f();
        }

        Vector3Float origin = rotation.origin();
        Vector3Float turn = rotation.rotation();
        return new Matrix4f().translation(origin.x(), origin.y(), origin.z())
                .rotateZYX(radians(turn.z()), radians(turn.y()), radians(turn.x()))
                .translate(-origin.x(), -origin.y(), -origin.z());
    }

    private void draw(Element element, Matrix4f transform) {
        element.faces().forEach((direction, face) -> {
            ModelTexture modelTexture = texture(this.model, face.texture());
            BufferedImage texture = modelTexture == null ? null : this.textures.apply(modelTexture);
            if (texture == null) {
                return;
            }

            Vector3Float size = element.to().subtract(element.from());
            Vector3Float normal = Vector3Float.ZERO.with(direction.axis(), direction.factor());
            Vector3Float up = switch (direction) {
                case UP -> new Vector3Float(0, 0, -1);
                case DOWN -> new Vector3Float(0, 0, 1);
                default -> new Vector3Float(0, 1, 0);
            };
            Vector3Float across = up.crossProduct(normal).multiply(size);
            Vector3Float down = up.multiply(size).multiply(-1);
            Vector3Float center = element.from().add(size.divide(2)).add(normal.multiply(size).divide(2));
            Vector3Float corner = center.subtract(across.divide(2)).subtract(down.divide(2));

            this.draw(texture, face, this.brightness(direction, element.shade()),
                    transform.transformPosition(vector(corner)), transform.transformDirection(vector(across)), transform.transformDirection(vector(down)));
        });
    }

    // Goes over the pixels of the icon that can be on the face, and finds where on the face they are
    private void draw(BufferedImage texture, ElementFace face, float brightness, Vector3f corner, Vector3f across, Vector3f down) {
        float area = across.x * down.y - across.y * down.x;
        if (area <= 0) {
            return; // Seen from behind
        }

        int left = (int) Math.floor(corner.x + Math.min(0, across.x) + Math.min(0, down.x));
        int right = (int) Math.ceil(corner.x + Math.max(0, across.x) + Math.max(0, down.x));
        int top = (int) Math.floor(corner.y + Math.min(0, across.y) + Math.min(0, down.y));
        int bottom = (int) Math.ceil(corner.y + Math.max(0, across.y) + Math.max(0, down.y));
        for (int y = Math.max(0, top); y < Math.min(SIZE, bottom); y++) {
            for (int x = Math.max(0, left); x < Math.min(SIZE, right); x++) {
                float offsetX = x + 0.5f - corner.x;
                float offsetY = y + 0.5f - corner.y;
                float u = (offsetX * down.y - offsetY * down.x) / area;
                float v = (offsetY * across.x - offsetX * across.y) / area;
                if (u >= 0 && u < 1 && v >= 0 && v < 1) {
                    this.draw(x, y, corner.z + u * across.z + v * down.z, pixel(texture, face, u, v), brightness);
                }
            }
        }
    }

    private void draw(int x, int y, float depth, int color, float brightness) {
        if (color >>> 24 < MIN_ALPHA || depth < this.depths[y * SIZE + x]) {
            return;
        }

        this.depths[y * SIZE + x] = depth;
        int red = (int) ((color >> 16 & 0xFF) * brightness);
        int green = (int) ((color >> 8 & 0xFF) * brightness);
        int blue = (int) ((color & 0xFF) * brightness);
        this.icon.setRGB(x, y, color & 0xFF000000 | red << 16 | green << 8 | blue);
    }

    private static int pixel(BufferedImage texture, ElementFace face, float u, float v) {
        for (int turned = 0; turned < face.rotation(); turned += 90) {
            float before = u;
            u = v;
            v = 1 - before;
        }

        TextureUV uv = face.uv();
        float x = uv.from().x() + u * (uv.to().x() - uv.from().x());
        float y = uv.from().y() + v * (uv.to().y() - uv.from().y());
        return texture.getRGB(Math.clamp((int) (x * texture.getWidth()), 0, texture.getWidth() - 1),
                Math.clamp((int) (y * texture.getHeight()), 0, texture.getHeight() - 1));
    }

    // Java lights an item from the front, or from the side as if it was a block
    private float brightness(CubeFace face, boolean shade) {
        if (!shade || this.model.guiLight() == Model.GuiLight.FRONT) {
            return 1;
        }
        return switch (face) {
            case UP -> 1;
            case NORTH, SOUTH -> 0.8f;
            case EAST, WEST -> 0.6f;
            case DOWN -> 0.5f;
        };
    }

    /**
     * Gets the texture that a face refers to.
     *
     * @param model the model of the face
     * @param reference the name of the texture in the model
     * @return the texture, or null if the model doesn't have it
     */
    @Nullable
    static ModelTexture texture(@NotNull Model model, @Nullable String reference) {
        ModelTexture texture = null;
        // A texture can refer to another one. More steps than there are textures means that they go around in a circle
        for (int step = 0; reference != null && step <= model.textures().variables().size(); step++) {
            texture = model.textures().variables().get(reference.replace("#", ""));
            reference = texture == null ? null : texture.reference();
        }
        return texture == null || texture.key() == null ? null : texture;
    }

    private static Vector3f vector(Vector3Float vector) {
        return new Vector3f(vector.x(), vector.y(), vector.z());
    }

    private static float radians(float degrees) {
        return (float) Math.toRadians(degrees);
    }
}
