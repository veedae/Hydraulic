package org.geysermc.hydraulic.mixin.create;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

@Pseudo
@Mixin(targets = "com.zurrtum.create.content.logistics.item.filter.attribute.ItemAttribute", remap = false)
public interface ItemAttributeInvoker {
    @Accessor("CODEC")
    static Codec<ItemAttributeInvoker> hydraulic$getCodec() {
        throw new AssertionError();
    }

    @Invoker("getAllAttributes")
    static List<ItemAttributeInvoker> hydraulic$getAllAttributes(ItemStack item, Level level) {
        throw new AssertionError();
    }

    @Invoker("format")
    MutableComponent hydraulic$format(boolean inverted);
}
