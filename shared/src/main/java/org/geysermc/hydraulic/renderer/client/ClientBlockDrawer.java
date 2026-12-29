package org.geysermc.hydraulic.renderer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.LayerDefinitions;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.object.skull.SkullModel;
import net.minecraft.client.model.object.skull.SkullModelBase;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.Vec3;
import org.geysermc.hydraulic.renderer.BlockDrawer;
import org.geysermc.hydraulic.renderer.DrawnCube;
import org.geysermc.hydraulic.renderer.FluidTextures;
import org.geysermc.hydraulic.util.HydraulicKey;
import org.geysermc.hydraulic.util.ImageUtil;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Draws blocks with the classes of the client.
 */
public final class ClientBlockDrawer implements BlockDrawer {
    // Some renderers turn things to the camera, or only draw what is close to it
    private static final Vec3 CAMERA_OFFSET = new Vec3(0, 0, -3);

    private final Map<ModelLayerLocation, LayerDefinition> layers = new HashMap<>(LayerDefinitions.createRoots());
    private final DrawingRecorder recorder = new DrawingRecorder();
    private final BlockEntityRendererProvider.Context context = new BlockEntityRendererProvider.Context(
            null, null, null, null, new EntityModelSet(this.layers), null, this.recorder::sprite, null);
    private final Map<String, SkullRenderer.Skull> skulls = new HashMap<>();
    private final Map<BlockEntityType<?>, BlockEntityRenderer<?, ?>> renderers = new HashMap<>(BlockEntityRenderers.createEntityRenderers(this.context));

    @Override
    public void addLayer(@NotNull Identifier model, @NotNull String layer, @NotNull Object definition) {
        this.layers.put(new ModelLayerLocation(model, layer), (LayerDefinition) definition);
    }

    @Override
    public void addRenderer(@NotNull BlockEntityType<?> type, @NotNull Object provider) {
        BlockEntityRenderer<?, ?> renderer = ((BlockEntityRendererProvider<?, ?>) provider).create(this.context);
        this.renderers.put(type, renderer.getClass() == SkullBlockRenderer.class ? new SkullRenderer(this.context, this.skulls) : renderer);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void addSkull(SkullBlock.@NotNull Type type, @NotNull Identifier texture, @NotNull Object model) {
        SkullModelBase skull = model instanceof ModelLayerLocation location
                ? new SkullModel(this.context.bakeLayer(location))
                : ((Function<EntityModelSet, SkullModelBase>) model).apply(this.context.entityModelSet());
        this.skulls.put(type.getSerializedName(), new SkullRenderer.Skull(skull, texture));
    }

    @Override
    public boolean hasRenderer(@NotNull BlockEntityType<?> type) {
        return this.renderers.containsKey(type);
    }

    @Override
    @NotNull
    public FluidTextures fluid(@NotNull Object model) {
        FluidModel.Unbaked fluid = (FluidModel.Unbaked) model;
        // All blocks of a fluid usually have the same tint, so any can be used to get it
        int tint = fluid.tintSource() == null ? ImageUtil.UNTINTED : fluid.tintSource().color(Blocks.WATER.defaultBlockState()) & ImageUtil.UNTINTED;
        return new FluidTextures(HydraulicKey.of(fluid.stillMaterial().sprite()), HydraulicKey.of(fluid.flowingMaterial().sprite()), tint);
    }

    @Override
    @NotNull
    @SuppressWarnings("unchecked")
    public List<DrawnCube> draw(@NotNull BlockEntity entity) {
        this.recorder.takeCubes();
        this.draw((BlockEntityRenderer<BlockEntity, BlockEntityRenderState>) this.renderers.get(entity.getType()), entity);
        return this.recorder.takeCubes();
    }

    private <S extends BlockEntityRenderState> void draw(@NotNull BlockEntityRenderer<BlockEntity, S> renderer, @NotNull BlockEntity entity) {
        S state = renderer.createRenderState();
        CameraRenderState camera = new CameraRenderState();
        camera.pos = Vec3.atCenterOf(entity.getBlockPos()).add(CAMERA_OFFSET);
        renderer.extractRenderState(entity, state, 0, camera.pos, null);
        renderer.submit(state, new PoseStack(), this.recorder.collector(), camera);
    }
}
