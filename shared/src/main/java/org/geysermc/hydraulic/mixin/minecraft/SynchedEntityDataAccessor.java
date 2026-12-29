package org.geysermc.hydraulic.mixin.minecraft;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.ClassTreeIdRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes how many values each entity class syncs to clients.
 */
@Mixin(SynchedEntityData.class)
public interface SynchedEntityDataAccessor {

    /**
     * Gets the registry handing out ids to the values entity classes sync.
     *
     * @return the registry
     */
    @Accessor("ID_REGISTRY")
    static ClassTreeIdRegistry hydraulic$idRegistry() {
        throw new AssertionError();
    }
}
