package org.geysermc.hydraulic.mixin.conduit;

import org.geysermc.conduit.shaded.org.objectweb.asm.tree.JumpInsnNode;
import org.geysermc.conduit.shaded.org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;

@Mixin(targets = "org.geysermc.conduit.asm.CallScanner", remap = false)
public class CallScannerMixin {
    private static final int MAX_FORWARDER_JUMPS = 4;

    /**
     * Methods that only pass a registration on are simple. Finding out if a complex one does can take minutes
     */
    @Inject(method = "readsFieldAndCallsInterface", at = @At("HEAD"), cancellable = true)
    private static void skipComplexMethods(MethodNode method, CallbackInfoReturnable<Boolean> cir) {
        if (Arrays.stream(method.instructions.toArray()).filter(JumpInsnNode.class::isInstance).count() > MAX_FORWARDER_JUMPS) {
            cir.setReturnValue(false);
        }
    }
}
