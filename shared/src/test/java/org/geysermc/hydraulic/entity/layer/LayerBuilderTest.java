package org.geysermc.hydraulic.entity.layer;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.MeshTransformer;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.geysermc.conduit.Value;
import org.geysermc.hydraulic.entity.JavaEntityModel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LayerBuilderTest {
    private final LayerBuilder builder = new LayerBuilder(LayerBuilderTest.class.getClassLoader());

    @Test
    void runsLoopsHelpersAndLookups() throws ReflectiveOperationException {
        JavaEntityModel model = this.build("createSpikes", List.of());
        assertEquals(64, model.textureWidth());
        assertEquals(32, model.textureHeight());
        assertEquals(List.of("spike0", "spike1", "spike2"), model.parts().stream().map(JavaEntityModel.Part::name).toList());

        JavaEntityModel.Part last = model.parts().getLast();
        assertEquals((float) Math.cos(2), last.pose().x(), 1e-6f);
        assertEquals(9f, last.cubes().getFirst().height());
        assertEquals(List.of("tip"), last.children().stream().map(JavaEntityModel.Part::name).toList());
    }

    @Test
    void keepsTheScaleOfTheMesh() throws ReflectiveOperationException {
        assertEquals(2f, this.build("createLarge", List.of()).scale());
    }

    @Test
    void startsFromVanillaMeshes() throws ReflectiveOperationException {
        JavaEntityModel model = this.build("createPlayer", List.of());
        JavaEntityModel.Part head = model.parts().stream().filter(part -> part.name().equals("head")).findFirst().orElseThrow();
        assertEquals(List.of("hat", "horn"), head.children().stream().map(JavaEntityModel.Part::name).sorted().toList());
        // Slim arms are three wide
        JavaEntityModel.Part arm = model.parts().stream().filter(part -> part.name().equals("left_arm")).findFirst().orElseThrow();
        assertEquals(3f, arm.cubes().getFirst().width());
        assertEquals(0.5f, arm.cubes().getFirst().inflate());
    }

    @Test
    void takesDefinitionsBuiltBeforeRegistering() throws ReflectiveOperationException {
        Value definition = new Value.StaticCall(name(SpikeModel.class), "createSpikes", List.of());
        Value supplier = new Value.Lambda("get", "()Ljava/util/function/Supplier;", name(LayerBuilderTest.class), "lambda$supplier", "", true, List.of(definition));
        assertThrows(NoSuchMethodException.class, () -> this.builder.build(supplier));
        assertEquals(3, this.builder.build(definition).build("test", "spikes", "main").parts().size());
    }

    private JavaEntityModel build(String method, List<Value> captures) throws ReflectiveOperationException {
        Value reference = new Value.Lambda("get", "()Ljava/util/function/Supplier;", name(SpikeModel.class), method,
                "()Lnet/minecraft/client/model/geom/builders/LayerDefinition;", true, captures);
        return this.builder.build(reference).build("test", "spikes", "main");
    }

    private static String name(Class<?> type) {
        return type.getName().replace('.', '/');
    }

    static class SpikeModel extends EntityModel<EntityRenderState> {
        private static final int[][] SIZES = {{1, 3}, {2, 6}, {3, 9}};
        // Client code the layers don't need, which fails without a game running
        private static final KeyMapping KEY = new KeyMapping("key.test", 1, KeyMapping.Category.MISC);
        private static final KeyHolder HOLDER = new KeyHolder(KEY);

        SpikeModel(ModelPart root) {
            super(root);
        }

        static LayerDefinition createSpikes() {
            MeshDefinition mesh = new MeshDefinition();
            for (int i = 0; i < SIZES.length; i++) {
                addSpike(mesh.getRoot(), i);
            }
            return LayerDefinition.create(mesh, 64, 32);
        }

        static LayerDefinition createLarge() {
            return createSpikes().apply(MeshTransformer.scaling(2f));
        }

        static LayerDefinition createPlayer() {
            MeshDefinition mesh = PlayerModel.createMesh(new CubeDeformation(0.5f), true);
            mesh.getRoot().getChild("head").addOrReplaceChild("horn", CubeListBuilder.create().addBox(0, 0, 0, 1, 1, 1), PartPose.ZERO);
            return LayerDefinition.create(mesh, 64, 64);
        }

        private static void addSpike(PartDefinition root, int index) {
            PartDefinition spike = root.addOrReplaceChild("spike" + index,
                    CubeListBuilder.create().addBox(0, 0, 0, SIZES[index][0], SIZES[index][1], SIZES[index][0]),
                    PartPose.offset((float) Math.cos(index), 0, 0));
            spike.addOrReplaceChild("tip", CubeListBuilder.create(), PartPose.ZERO);
        }
    }
}
