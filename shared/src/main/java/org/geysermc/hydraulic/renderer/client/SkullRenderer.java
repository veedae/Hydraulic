package org.geysermc.hydraulic.renderer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.object.skull.SkullModelBase;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.blockentity.state.SkullBlockRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Draws skulls, including the ones of mods. Each platform changes the one of vanilla in its own way to support those.
 */
final class SkullRenderer extends SkullBlockRenderer {
    // The name of the type, as mods can register an equal type instead of the one of the block -> the skull
    private final Map<String, Skull> skulls;

    /**
     * @param context the context to create vanilla's renderer with
     * @param skulls the skulls that mods add, by the name of their type
     */
    SkullRenderer(@NotNull BlockEntityRendererProvider.Context context, @NotNull Map<String, Skull> skulls) {
        super(context);
        this.skulls = skulls;
    }

    @Override
    public void submit(SkullBlockRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        Skull skull = this.skulls.get(state.skullType.getSerializedName());
        if (skull == null) {
            super.submit(state, poseStack, collector, camera);
            return;
        }

        poseStack.pushPose();
        poseStack.mulPose(state.transformation);
        submitSkull(state.animationProgress, poseStack, collector, state.lightCoords, skull.model(), getSkullRenderType(state.skullType, skull.texture()), 0, null);
        poseStack.popPose();
    }

    /**
     * What a type of skull looks like.
     *
     * @param model the model
     * @param texture the location of the texture
     */
    record Skull(@NotNull SkullModelBase model, @NotNull Identifier texture) {
    }
}
