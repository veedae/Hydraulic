package org.geysermc.hydraulic.mixin.geyser;

import io.netty.buffer.ByteBuf;
import org.geysermc.hydraulic.sound.ModdedSounds;
import org.geysermc.mcprotocollib.protocol.codec.MinecraftTypes;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.Function;
import java.util.function.IntFunction;

@Mixin(value = MinecraftTypes.class, remap = false)
public abstract class MinecraftTypesMixin {
    // TODO: Temporary custom sound passthrough until we have a proper fix in place.
    @Redirect(
        method = "readSound(Lio/netty/buffer/ByteBuf;)Lorg/geysermc/mcprotocollib/protocol/data/game/level/sound/Sound;",
        at = @At(
            value = "INVOKE",
            target = ModdedSounds.READ_BY_ID
        )
    )
    private static Object hydraulic$readModdedSound(ByteBuf buf, IntFunction<Object> byId, Function<ByteBuf, Object> direct) {
        return ModdedSounds.read(buf, byId, direct);
    }

    /**
     * Lets entities stand in poses that mods add, as Geyser would otherwise drop everything the server says about them.
     */
    @ModifyArg(
        method = "readPose",
        at = @At(
            value = "INVOKE",
            target = "Lorg/geysermc/mcprotocollib/protocol/data/game/entity/metadata/Pose;from(I)Lorg/geysermc/mcprotocollib/protocol/data/game/entity/metadata/Pose;"
        )
    )
    private static int hydraulic$standInModdedPoses(int id) {
        return id < Pose.values().length ? id : Pose.STANDING.ordinal();
    }
}
