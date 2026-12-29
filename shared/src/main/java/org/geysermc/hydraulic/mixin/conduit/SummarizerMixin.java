package org.geysermc.hydraulic.mixin.conduit;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.geysermc.conduit.Value;
import org.geysermc.conduit.asm.Summarizer;
import org.geysermc.hydraulic.entity.animation.Values;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps fields that hold something a mod registers, rather than replacing them with the call that registers it.
 * Values worked out while the server runs would otherwise register it a second time.
 */
@Mixin(value = Summarizer.class, remap = false)
public class SummarizerMixin {
    @ModifyReturnValue(method = "staticField", at = @At("RETURN"))
    private Value keepRegistered(Value value, String owner, String name) {
        // Suppliers capture what they registered
        boolean called = value instanceof Value.StaticCall || value instanceof Value.InstanceCall || value instanceof Value.Lambda;
        return called && Values.contains(value, SummarizerMixin::registers) ? new Value.Field(owner, name) : value;
    }

    @Unique
    private static boolean registers(Value value) {
        String method = switch (value) {
            case Value.StaticCall call -> call.methodName();
            case Value.InstanceCall call -> call.methodName();
            default -> "";
        };

        // Mods name their own helpers after what they register, such as registerItem
        return method.startsWith("register") || method.equals("defineId");
    }
}
