package org.geysermc.hydraulic.fabric.mixin.minecraft;

import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import org.geysermc.hydraulic.util.VanillaIds;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Comparator;

/**
 * Geyser expects everything from vanilla to have its usual id, but some mods register their content before that.
 * Fabric tells Java players about the ids of a server, so those can be in any order for them.
 */
@Mixin(MappedRegistry.class)
public abstract class MappedRegistryMixin<T> {
    @Shadow
    @Final
    private ResourceKey<? extends Registry<T>> key;

    @Shadow
    @Final
    private ObjectList<Holder.Reference<T>> byId;

    @Shadow
    @Final
    private Reference2IntMap<T> toId;

    @Shadow
    private boolean frozen;

    @Inject(method = "freeze", at = @At("HEAD"))
    private void hydraulic$moveVanillaFirst(CallbackInfoReturnable<Registry<T>> cir) {
        if (this.frozen || !hydraulic$canReorder(this.key)) {
            return;
        }

        this.byId.sort(Comparator.comparing(holder -> !VanillaIds.isVanilla(holder.key().identifier())));
        for (int id = 0; id < this.byId.size(); id++) {
            this.toId.put(this.byId.get(id).value(), id);
        }
    }

    // The ids of block and fluid states depend on the order of these, and are given out while they are registered
    @Unique
    private static boolean hydraulic$canReorder(ResourceKey<?> registry) {
        return BuiltInRegistries.REGISTRY.containsKey(registry.identifier())
                && !registry.equals(Registries.BLOCK) && !registry.equals(Registries.FLUID);
    }
}
