package org.geysermc.hydraulic.entity.layer.geom;

import net.minecraft.core.Direction;
import org.geysermc.hydraulic.entity.JavaEntityModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Collects the cubes of a part.
 */
public final class CubeListBuilder {
    private final List<JavaEntityModel.Cube> cubes = new ArrayList<>();
    private int texOffsU;
    private int texOffsV;
    private boolean mirror;

    public static CubeListBuilder create() {
        return new CubeListBuilder();
    }

    public CubeListBuilder texOffs(int u, int v) {
        this.texOffsU = u;
        this.texOffsV = v;
        return this;
    }

    public CubeListBuilder mirror() {
        return this.mirror(true);
    }

    public CubeListBuilder mirror(boolean mirror) {
        this.mirror = mirror;
        return this;
    }

    public CubeListBuilder addBox(float x, float y, float z, float width, float height, float depth) {
        return this.addBox(x, y, z, width, height, depth, CubeDeformation.NONE);
    }

    public CubeListBuilder addBox(float x, float y, float z, float width, float height, float depth, boolean mirror) {
        return this.add(x, y, z, width, height, depth, CubeDeformation.NONE, mirror);
    }

    public CubeListBuilder addBox(float x, float y, float z, float width, float height, float depth, Set<Direction> visibleSides) {
        return this.addBox(x, y, z, width, height, depth, CubeDeformation.NONE);
    }

    public CubeListBuilder addBox(float x, float y, float z, float width, float height, float depth, CubeDeformation deformation) {
        return this.add(x, y, z, width, height, depth, deformation, this.mirror);
    }

    public CubeListBuilder addBox(float x, float y, float z, float width, float height, float depth, CubeDeformation deformation,
                                  float texScaleU, float texScaleV) {
        return this.addBox(x, y, z, width, height, depth, deformation);
    }

    public CubeListBuilder addBox(String name, float x, float y, float z, float width, float height, float depth) {
        return this.addBox(x, y, z, width, height, depth, CubeDeformation.NONE);
    }

    public CubeListBuilder addBox(String name, float x, float y, float z, float width, float height, float depth, CubeDeformation deformation) {
        return this.addBox(x, y, z, width, height, depth, deformation);
    }

    public CubeListBuilder addBox(String name, float x, float y, float z, int width, int height, int depth, int u, int v) {
        return this.addBox(name, x, y, z, width, height, depth, CubeDeformation.NONE, u, v);
    }

    public CubeListBuilder addBox(String name, float x, float y, float z, int width, int height, int depth, CubeDeformation deformation, int u, int v) {
        return this.texOffs(u, v).addBox(x, y, z, width, height, depth, deformation);
    }

    public List<JavaEntityModel.Cube> getCubes() {
        return List.copyOf(this.cubes);
    }

    private CubeListBuilder add(float x, float y, float z, float width, float height, float depth, CubeDeformation deformation, boolean mirror) {
        this.cubes.add(new JavaEntityModel.Cube(this.texOffsU, this.texOffsV, x, y, z, width, height, depth, deformation.growX(), mirror));
        return this;
    }
}
