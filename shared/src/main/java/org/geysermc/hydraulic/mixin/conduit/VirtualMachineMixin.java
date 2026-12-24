package org.geysermc.hydraulic.mixin.conduit;

import org.geysermc.conduit.VirtualMachine;
import org.geysermc.conduit.asm.CallScanner;
import org.geysermc.hydraulic.entity.conduit.Registrations;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Map;

@Mixin(value = VirtualMachine.class, remap = false)
public class VirtualMachineMixin {
    @Shadow
    @Final
    private Map<String, Class<?>> handlers;

    /**
     * Conduit can only find calls to a class it knows
     */
    @ModifyArg(
        method = "execute",
        at = @At(
            value = "INVOKE",
            target = "Lorg/geysermc/conduit/asm/CallScanner;<init>(Lorg/geysermc/conduit/asm/ConduitClassLoader;Lorg/geysermc/conduit/asm/CallScanner$Predicate;Lorg/geysermc/conduit/asm/CallScanner$Sink;)V"
        )
    )
    private CallScanner.Predicate findRegistrations(CallScanner.Predicate predicate) {
        return (owner, name, descriptor) -> predicate.matches(owner, name, descriptor) || Registrations.matches(owner, descriptor);
    }

    @ModifyVariable(method = "dispatch", at = @At("HEAD"), argsOnly = true)
    private CallScanner.CallMatch unifyRegistrations(CallScanner.CallMatch match) {
        return this.handlers.containsKey(match.owner()) ? match : Registrations.unify(match);
    }
}
