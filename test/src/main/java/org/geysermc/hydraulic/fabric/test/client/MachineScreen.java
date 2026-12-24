package org.geysermc.hydraulic.fabric.test.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.geysermc.hydraulic.fabric.test.menu.MachineMenu;

/**
 * A screen with a texture of its own, and an arrow that shows the progress.
 */
public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;
        MachineSprite.BACKGROUND.extract(graphics, x, y);
        MachineSprite.ARROW.extract(graphics, x + 79, y + 34, this.menu.progress());
    }
}
