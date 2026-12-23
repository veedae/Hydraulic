package org.geysermc.hydraulic.mixin.creative;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.kyori.adventure.key.Key;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import team.unnamed.creative.blockstate.BlockState;
import team.unnamed.creative.metadata.pack.PackFormat;
import team.unnamed.creative.serialize.minecraft.blockstate.BlockStateSerializer;

@Mixin(value = BlockStateSerializer.class, remap = false)

public class BlockStateSerializerMixin {
    private static Logger LOGGER = LoggerFactory.getLogger("BlockStateSerializerMixin");

    /**
     * This mixin prevents loading of the old forge_marker blockstates format as they are no longer supported
     * <p>
     * forge_marker was removed in 1.15 see <a href="https://docs.minecraftforge.net/en/1.14.x/models/blockstates/forgeBlockstates/">here</a> for more info
     */
    @Inject(
        method = "deserializeFromJson(Lcom/google/gson/JsonElement;Lnet/kyori/adventure/key/Key;Lteam/unnamed/creative/metadata/pack/PackFormat;)Lteam/unnamed/creative/blockstate/BlockState;",
        at = @At("HEAD"),
        cancellable = true
    )
    private void deserializeFromJson(JsonElement node, Key key, PackFormat packFormat, CallbackInfoReturnable<BlockState> cir) {
        JsonObject objectNode = node.getAsJsonObject();
        if (objectNode.has("forge_marker")) {
            // This was removed from forge in 1.15
            LOGGER.warn("Ignoring forge_marker blockstate: " + key);
            cir.setReturnValue(null);
        }
    }

    /**
     * Turn negative rotations into the matching positive ones, like the game does
     * Creative throws on them, which would leave out the whole block
     */
    @ModifyArg(
        method = "readVariant",
        at = @At(
            value = "INVOKE",
            target = "Lteam/unnamed/creative/blockstate/Variant$Builder;x(I)Lteam/unnamed/creative/blockstate/Variant$Builder;"
        )
    )
    private static int positiveX(int x) {
        return Math.floorMod(x, 360);
    }

    @ModifyArg(
        method = "readVariant",
        at = @At(
            value = "INVOKE",
            target = "Lteam/unnamed/creative/blockstate/Variant$Builder;y(I)Lteam/unnamed/creative/blockstate/Variant$Builder;"
        )
    )
    private static int positiveY(int y) {
        return Math.floorMod(y, 360);
    }
}
