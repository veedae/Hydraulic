package org.geysermc.hydraulic.mixin.conduit;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.geysermc.conduit.Value;
import org.geysermc.conduit.asm.ConduitClassLoader;
import org.geysermc.conduit.asm.Summarizer;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.ClassNode;
import org.geysermc.hydraulic.entity.animation.Values;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

@Mixin(value = Summarizer.class, remap = false)
public class SummarizerMixin {
    @Unique
    private static final Map<ConduitClassLoader, HashMap<String, ClassNode>> CLASSES = Collections.synchronizedMap(new WeakHashMap<>());

    /**
     * Shares the classes that were read between everything that follows the same mod's code, rather than reading them again each time.
     */
    @ModifyExpressionValue(
            method = "<init>(Lorg/geysermc/conduit/asm/ConduitClassLoader;Lorg/geysermc/conduit/asm/Opaque;)V",
            at = @At(value = "NEW", target = "java/util/HashMap", ordinal = 0)
    )
    private static HashMap<String, ClassNode> shareClasses(HashMap<String, ClassNode> classes, @Local(argsOnly = true) ConduitClassLoader loader) {
        return CLASSES.computeIfAbsent(loader, _ -> classes);
    }

    /**
     * Keeps fields that hold something a mod registers, rather than replacing them with the call that registers it.
     * Values worked out while the server runs would otherwise register it a second time.
     */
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
