package org.geysermc.hydraulic.fabric.test.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.gui.screens.MenuScreens;
import org.geysermc.hydraulic.fabric.test.ModEntities;
import org.geysermc.hydraulic.fabric.test.ModMenus;

public class HydraulicTestModClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModelLayerRegistry.registerModelLayer(CritterModel.LAYER, CritterModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(GolemModel.LAYER, GolemModel::createBodyLayer);

        EntityRendererRegistry.register(ModEntities.CRITTER, context -> new CritterRenderer<>(context, CritterModel::new));
        EntityRendererRegistry.register(ModEntities.GOLEM, GolemRenderer::new);

        MenuScreens.register(ModMenus.MACHINE, MachineScreen::new);
    }
}
