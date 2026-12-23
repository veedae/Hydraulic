package org.geysermc.hydraulic.mixin.geyser;

import com.google.common.collect.Interner;
import com.google.common.collect.Interners;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.cloudburstmc.nbt.NbtMap;
import org.geysermc.geyser.registry.populator.CustomBlockRegistryPopulator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = CustomBlockRegistryPopulator.class, remap = false)
public class CustomBlockRegistryPopulatorMixin {
    @Unique
    private static final Interner<NbtMap> SHARED = Interners.newWeakInterner();

    /**
     * Share equal components between block states and Bedrock versions
     * Mods can add a hundred thousand block states, whose components would need gigabytes of memory otherwise
     */
    @ModifyArg(
        method = "convertComponents",
        at = @At(
            value = "INVOKE",
            target = "Lorg/cloudburstmc/nbt/NbtMapBuilder;putCompound(Ljava/lang/String;Lorg/cloudburstmc/nbt/NbtMap;)Lorg/cloudburstmc/nbt/NbtMapBuilder;"
        )
    )
    private static NbtMap shareComponent(NbtMap component) {
        return SHARED.intern(component);
    }

    @ModifyReturnValue(method = "convertComponents", at = @At("RETURN"))
    private static NbtMap shareComponents(NbtMap components) {
        return SHARED.intern(components);
    }
}
