package org.geysermc.hydraulic.mixin.creative;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.kyori.adventure.key.Key;
import org.geysermc.hydraulic.block.ExtendedVariant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import team.unnamed.creative.blockstate.BlockState;
import team.unnamed.creative.blockstate.Variant;
import team.unnamed.creative.metadata.pack.PackFormat;
import team.unnamed.creative.serialize.minecraft.GsonUtil;
import team.unnamed.creative.serialize.minecraft.blockstate.BlockStateSerializer;

import java.util.List;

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
     * Reads what creative doesn't. Mod loaders also let mods add their own types of variants, which have to
     * be readable too as the file can still have normal ones. Those can have the usual properties in {@code state}.
     */
    @WrapMethod(method = "readVariant")
    private static Variant readExtendedVariant(JsonObject node, Operation<Variant> original) {
        JsonObject variantNode = node.deepCopy();
        boolean custom = node.has("type") || node.has("fabric:type");
        if (custom && node.get("state") instanceof JsonObject state) {
            state.asMap().forEach(variantNode::add);
        }
        if (custom && !(node.get("model") instanceof JsonPrimitive)) {
            variantNode.addProperty("model", "hydraulic:custom");
        }

        // The game also allows negative rotations
        for (String axis : List.of("x", "y", "z")) {
            variantNode.addProperty(axis, Math.floorMod(GsonUtil.getInt(variantNode, axis, 0), 360));
        }

        Variant variant = original.call(variantNode);
        ((ExtendedVariant) variant).hydraulic$extend(variantNode.get("z").getAsInt(), custom);
        return variant;
    }
}
