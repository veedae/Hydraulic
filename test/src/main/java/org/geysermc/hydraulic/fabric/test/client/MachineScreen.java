package org.geysermc.hydraulic.fabric.test.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import org.geysermc.hydraulic.fabric.test.HydraulicTestMod;
import org.geysermc.hydraulic.fabric.test.menu.MachineMenu;

/**
 * A screen with a texture of its own, and an arrow that shows the progress.
 */
public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private static final Identifier BACKGROUND = Identifier.fromNamespaceAndPath(HydraulicTestMod.MOD_ID, "textures/gui/container/machine.png");
    private static final int ARROW_WIDTH = 24;

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, x, y, 0, 0, this.imageWidth, this.imageHeight, 256, 256);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, x + 79, y + 34, 176, 14, ARROW_WIDTH * this.menu.progress() / 100, 17, 256, 256);
    }
}
