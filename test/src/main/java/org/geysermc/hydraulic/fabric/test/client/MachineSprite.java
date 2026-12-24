package org.geysermc.hydraulic.fabric.test.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.geysermc.hydraulic.fabric.test.HydraulicTestMod;

/**
 * The parts of the machine's texture, which many mods list like this instead of drawing them right in the screen.
 */
public enum MachineSprite {
    BACKGROUND(0, 0, 176, 166),
    ARROW(176, 14, 24, 17);

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(HydraulicTestMod.MOD_ID, "textures/gui/container/machine.png");

    private final int u;
    private final int v;
    private final int width;
    private final int height;

    MachineSprite(int u, int v, int width, int height) {
        this.u = u;
        this.v = v;
        this.width = width;
        this.height = height;
    }

    public void extract(GuiGraphicsExtractor graphics, int x, int y) {
        this.extract(graphics, x, y, 100);
    }

    public void extract(GuiGraphicsExtractor graphics, int x, int y, int percentage) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, this.u, this.v, this.width * percentage / 100, this.height, 256, 256);
    }
}
