package org.geysermc.hydraulic.mixin.create;

import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import org.geysermc.hydraulic.api.BlockSettings;
import org.geysermc.hydraulic.api.Setting;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * How a schematicannon builds, and the buttons that start and stop it.
 */
@Pseudo
@Mixin(targets = "com.zurrtum.create.content.schematics.cannon.SchematicannonBlockEntity", remap = false)
public abstract class SchematicannonBlockEntityMixin implements BlockSettings {
    @Unique
    private static final List<String> STATES = List.of("stopped", "paused", "running");
    // The last options of Create's packet are to run, to pause and to stop
    @Unique
    private static final int STOP_OPTION = 8;

    @Shadow
    public boolean sendUpdate;
    @Shadow
    public int replaceMode;
    @Shadow
    public boolean skipMissing;
    @Shadow
    public boolean replaceBlockEntities;

    @Override
    @NotNull
    public List<Setting> blockSettings(@NotNull ServerPlayer player, @NotNull BlockHitResult hit) {
        List<Component> modes = Stream.of("dontReplaceSolid", "replaceWithSolid", "replaceWithAny", "replaceWithEmpty")
                .<Component>map(mode -> Component.translatable("create.gui.schematicannon.option." + mode))
                .toList();
        List<Component> options = List.of(CommonComponents.GUI_NO, CommonComponents.GUI_YES);
        List<Setting> settings = new ArrayList<>(List.of(
                Setting.choice(Component.literal("Blocks in the way"), modes, this.replaceMode, mode -> {
                    this.replaceMode = mode;
                    this.sendUpdate = true;
                }),
                Setting.choice(Component.translatable("create.gui.schematicannon.option.skipMissing"), options, this.skipMissing ? 1 : 0, value -> {
                    this.skipMissing = value == 1;
                    this.sendUpdate = true;
                }),
                Setting.choice(Component.translatable("create.gui.schematicannon.option.skipBlockEntities"), options, this.replaceBlockEntities ? 0 : 1, value -> {
                    this.replaceBlockEntities = value == 0;
                    this.sendUpdate = true;
                })
        ));

        // Create only lets players who have the menu open start it
        if (player.containerMenu != player.inventoryMenu) {
            String state = ((BlockEntity) (Object) this).saveCustomOnly(player.registryAccess()).getStringOr("State", "");
            List<Component> states = STATES.stream().<Component>map(name -> Component.translatable("create.schematicannon.status." + name)).toList();
            settings.addFirst(Setting.choice(
                    Component.translatable("create.gui.schematicannon.title"), states, Math.max(0, STATES.indexOf(state)),
                    value -> hydraulic$configure(player, STOP_OPTION - value)
            ));
        }
        return settings;
    }

    @Unique
    private static void hydraulic$configure(ServerPlayer player, int option) {
        RegistryFriendlyByteBuf packet = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.registryAccess());
        packet.writeVarInt(option);
        packet.writeBoolean(true);
        ConfigureSchematicannonPacketAccessor.hydraulic$getCodec().decode(packet).handle(player.connection);
    }
}
