package org.geysermc.hydraulic.mixin.minecraft;

import net.minecraft.network.RegistryFriendlyByteBuf;
import org.geysermc.hydraulic.network.BedrockBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(RegistryFriendlyByteBuf.class)
public class RegistryFriendlyByteBufMixin implements BedrockBuffer {
    @Unique
    private boolean hydraulic$bedrock;

    @Override
    public boolean hydraulic$isBedrock() {
        return this.hydraulic$bedrock;
    }

    @Override
    public void hydraulic$markBedrock() {
        this.hydraulic$bedrock = true;
    }
}
