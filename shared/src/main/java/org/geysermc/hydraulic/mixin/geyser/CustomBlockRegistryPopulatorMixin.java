package org.geysermc.hydraulic.mixin.geyser;

import com.google.common.collect.Interner;
import com.google.common.collect.Interners;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.cloudburstmc.nbt.NbtMap;
import org.geysermc.geyser.registry.populator.CustomBlockRegistryPopulator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CustomBlockRegistryPopulator.class, remap = false)
public class CustomBlockRegistryPopulatorMixin {
    @Unique
    private static final Interner<NbtMap> hydraulic$NBT = Interners.newWeakInterner();

    /**
     * Keeps equal states and permutations in memory only once. Geyser converts them for every version of Bedrock, and most
     * blocks of the same type have the same ones (e.g. the shapes of walls), which adds up to gigabytes for large modpacks.
     */
    @ModifyExpressionValue(
        method = {"generateBlockPropertyData", "generateCustomBlockStates"},
        at = @At(value = "INVOKE", target = "Lorg/cloudburstmc/nbt/NbtMapBuilder;build()Lorg/cloudburstmc/nbt/NbtMap;")
    )
    private static NbtMap shareEqualNbt(NbtMap nbt) {
        return hydraulic$NBT.intern(nbt);
    }
}
