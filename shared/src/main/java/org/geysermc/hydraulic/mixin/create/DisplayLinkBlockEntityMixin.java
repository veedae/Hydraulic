package org.geysermc.hydraulic.mixin.create;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import org.geysermc.hydraulic.api.BlockSetting;
import org.geysermc.hydraulic.api.BlockSettings;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;

/**
 * What a display link reads from the block it's attached to, and the line it writes that to.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity",
        "com.zurrtum.create.content.redstone.displayLink.DisplayLinkBlockEntity"
}, remap = false)
public abstract class DisplayLinkBlockEntityMixin extends BlockEntity implements BlockSettings {
    // As many as a lectern has pages, which are the most that anything has
    @Unique
    private static final int MAX_LINES = 50;

    @Shadow
    public int targetLine;

    private DisplayLinkBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Shadow
    public abstract BlockPos getSourcePosition();

    @Shadow
    public abstract CompoundTag getSourceConfig();

    @Shadow
    public abstract void updateGatheredData();

    @Override
    @NotNull
    public List<BlockSetting> blockSettings(@NotNull ServerPlayer player, @NotNull BlockHitResult hit) {
        List<DisplaySourceInvoker> sources = DisplaySourceInvoker.hydraulic$getAll(player.level(), this.getSourcePosition()).stream()
                .map(DisplaySourceInvoker.class::cast)
                .toList();
        if (sources.isEmpty()) {
            player.sendSystemMessage(Component.translatable("create.display_link.no_source"));
            return List.of();
        }

        List<String> ids = sources.stream().map(source -> source.hydraulic$getId().toString()).toList();
        String id = this.getSourceConfig().getStringOr("Id", "");
        if (!ids.contains(id)) {
            // Java players choose the first one too when they close the screen
            id = ids.getFirst();
            this.hydraulic$changeSource("Id", id);
        }

        return List.of(
                BlockSetting.choice(
                        Component.translatable("create.display_link.information_type"),
                        sources.stream().map(DisplaySourceInvoker::hydraulic$getName).toList(),
                        ids.indexOf(id),
                        source -> this.hydraulic$changeSource("Id", ids.get(source))
                ),
                BlockSetting.number(Component.translatable("create.display_link.display_on"), 1, MAX_LINES, this.targetLine + 1, line -> {
                    this.targetLine = line - 1;
                    this.updateGatheredData();
                }),
                BlockSetting.text(
                        Component.translatable("create.display_source.label"),
                        this.getSourceConfig().getStringOr("Label", ""),
                        label -> this.hydraulic$changeSource("Label", label)
                )
        );
    }

    @Unique
    private void hydraulic$changeSource(String key, String value) {
        CompoundTag link = this.saveCustomOnly(this.level.registryAccess());
        CompoundTag source = link.getCompoundOrEmpty("Source").copy();
        source.putString(key, value);
        link.put("Source", source);
        this.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, this.level.registryAccess(), link));
        this.updateGatheredData();
    }
}
