package org.geysermc.hydraulic.block;

import net.kyori.adventure.key.Key;
import net.minecraft.resources.Identifier;
import org.geysermc.hydraulic.renderer.DrawnCube;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import team.unnamed.creative.model.ModelTexture;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

class DrawnModelsTest {
    private final DrawnModels models = new DrawnModels(Key.key("test", "chest"), Map.of());

    @Test
    void sharesTurnedModels() {
        DrawnModels.DrawnModel north = this.models.get(List.of(face(0xFFFFFF, 0)), null);
        assertEquals(ModelRotation.NONE, north.rotation());

        for (int turns = 1; turns < 4; turns++) {
            DrawnModels.DrawnModel turned = this.models.get(List.of(face(0xFFFFFF, turns)), null);
            assertSame(north.model(), turned.model());
            assertEquals(new ModelRotation(0, turns * 90, 0, false), turned.rotation());
        }
    }

    @Test
    void tellsColorsApart() {
        DrawnModels.DrawnModel plain = this.models.get(List.of(face(0xFFFFFF, 0)), null);
        DrawnModels.DrawnModel red = this.models.get(List.of(face(0xFF0000, 0)), null);
        assertNotSame(plain.model(), red.model());
        assertEquals(List.of(), plain.tints().layers());
        assertEquals(List.of(new BlockTint(null, 0xFF0000)), red.tints().layers());
    }

    @Test
    void separatesLayers() {
        BlockModel model = this.models.get(List.of(face(0xFFFFFF, 0), face(0xFF0000, 0)), null).model();
        assertEquals(2, model.elements().size());
        assertNotSame(model.elements().getFirst().from(), model.elements().getLast().from());
        assertEquals(model.elements().getFirst().from().x() - 0.01f, model.elements().getLast().from().x(), 1.0E-4f);
    }

    @Test
    void usesParticleTexture() {
        ModelTexture particle = ModelTexture.ofKey(Key.key("block/oak_planks"));
        assertEquals(particle, this.models.get(List.of(face(0xFFFFFF, 0)), particle).model().texture(BlockModel.PARTICLE));
    }

    /**
     * Makes a face on the north of a block, turned clockwise when seen from above like the variants of blocks.
     */
    private static DrawnCube face(int color, int turns) {
        Matrix4f pose = new Matrix4f().translation(0.5f, 0, 0.5f).rotateY((float) Math.toRadians(-90 * turns)).translate(-0.5f, 0, -0.5f);
        return new DrawnCube(Identifier.fromNamespaceAndPath("test", "entity/chest"), color, pose, List.of(new DrawnCube.Face(List.of(
                corner(0.75f, 0.5f, 0, 0), corner(0.75f, 0.25f, 0, 1), corner(0.25f, 0.25f, 1, 1), corner(0.25f, 0.5f, 1, 0)))));
    }

    private static DrawnCube.Corner corner(float x, float y, float u, float v) {
        return new DrawnCube.Corner(new Vector3f(x, y, 0.125f), u, v);
    }
}
