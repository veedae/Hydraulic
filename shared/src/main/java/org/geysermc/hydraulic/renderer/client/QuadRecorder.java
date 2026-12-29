package org.geysermc.hydraulic.renderer.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.resources.Identifier;
import org.geysermc.hydraulic.renderer.DrawnCube;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Makes a face out of every four corners that are drawn.
 */
final class QuadRecorder implements VertexConsumer {
    private final DrawingRecorder recorder;
    private final Identifier texture;
    private final List<DrawnCube.Corner> corners = new ArrayList<>();
    private Vector3f position;
    private int color = -1;

    /**
     * @param recorder what to add the faces to
     * @param texture the texture, or null if the positions on it are of a sprite
     */
    QuadRecorder(@NotNull DrawingRecorder recorder, @Nullable Identifier texture) {
        this.recorder = recorder;
        this.texture = texture;
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        this.position = new Vector3f(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        return this.setColor(a << 24 | r << 16 | g << 8 | b);
    }

    @Override
    public VertexConsumer setColor(int color) {
        this.color = color;
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        this.corners.add(new DrawnCube.Corner(this.position, u, v));
        if (this.corners.size() == 4) {
            this.recorder.drawFace(this.texture, this.color, List.copyOf(this.corners));
            this.corners.clear();
        }
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer setUv3(float u, float v) {
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        return this;
    }

    @Override
    public VertexConsumer setLineWidth(float width) {
        return this;
    }
}
