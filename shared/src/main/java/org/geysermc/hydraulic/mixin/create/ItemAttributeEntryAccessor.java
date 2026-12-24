package org.geysermc.hydraulic.mixin.create;

import com.mojang.serialization.Codec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "com.zurrtum.create.infrastructure.component.ItemAttributeEntry", remap = false)
public interface ItemAttributeEntryAccessor {
    @Accessor("CODEC")
    static Codec<Object> hydraulic$getCodec() {
        throw new AssertionError();
    }
}
