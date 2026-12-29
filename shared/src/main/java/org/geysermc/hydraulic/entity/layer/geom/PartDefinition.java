package org.geysermc.hydraulic.entity.layer.geom;

import org.geysermc.hydraulic.entity.JavaEntityModel;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * A part, with the cubes and other parts attached to it.
 */
public final class PartDefinition {
    private final List<JavaEntityModel.Cube> cubes;
    private final PartPose pose;
    private final Map<String, PartDefinition> children = new LinkedHashMap<>();

    PartDefinition(List<JavaEntityModel.Cube> cubes, PartPose pose) {
        this.cubes = cubes;
        this.pose = pose;
    }

    void addAll(List<JavaEntityModel.Part> parts, CubeDeformation deformation) {
        for (JavaEntityModel.Part part : parts) {
            List<JavaEntityModel.Cube> cubes = part.cubes().stream().map(cube -> cube.inflated(deformation.growX())).toList();
            PartDefinition child = new PartDefinition(cubes, PartPose.of(part.pose()));
            child.addAll(part.children(), deformation);
            this.children.put(part.name(), child);
        }
    }

    public PartDefinition addOrReplaceChild(String name, CubeListBuilder cubes, PartPose pose) {
        return this.addOrReplaceChild(name, new PartDefinition(cubes.getCubes(), pose));
    }

    public PartDefinition addOrReplaceChild(String name, PartDefinition child) {
        PartDefinition previous = this.children.put(name, child);
        if (previous != null) {
            child.children.putAll(previous.children);
        }
        return child;
    }

    public PartDefinition getChild(String name) {
        return this.children.get(name);
    }

    public Set<Map.Entry<String, PartDefinition>> getChildren() {
        return this.children.entrySet();
    }

    public PartDefinition clearChild(String name) {
        return this.addOrReplaceChild(name, new PartDefinition(List.of(), this.children.get(name).pose));
    }

    public PartDefinition clearRecursively() {
        for (String name : List.copyOf(this.children.keySet())) {
            this.clearChild(name).clearRecursively();
        }
        return this;
    }

    public void retainPartsAndChildren(Set<String> names) {
        for (String name : List.copyOf(this.children.keySet())) {
            if (!names.contains(name)) {
                this.clearChild(name).retainPartsAndChildren(names);
            }
        }
    }

    public void retainExactParts(Set<String> names) {
        for (String name : List.copyOf(this.children.keySet())) {
            if (names.contains(name)) {
                this.children.get(name).clearRecursively();
            } else {
                this.clearChild(name).retainExactParts(names);
            }
        }
    }

    public PartDefinition transformed(UnaryOperator<PartPose> function) {
        PartDefinition transformed = new PartDefinition(this.cubes, function.apply(this.pose));
        transformed.children.putAll(this.children);
        return transformed;
    }

    PartPose pose() {
        return this.pose;
    }

    List<JavaEntityModel.Part> build() {
        return this.children.entrySet().stream()
                .map(child -> new JavaEntityModel.Part(child.getKey(), child.getValue().pose.build(), child.getValue().cubes, child.getValue().build()))
                .toList();
    }
}
